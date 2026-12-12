package com.bluemoon.identity.security;

import com.bluemoon.common.exception.ApiErrorWriter;
import com.bluemoon.common.security.CurrentUser;
import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

/**
 * Turns a {@code Bearer} token into a {@link com.bluemoon.common.security.CurrentUser} principal.
 * <ul>
 *   <li>No Bearer header: passes through; a protected endpoint then gets 401 from the entry point.</li>
 *   <li>Invalid or expired token, deleted account, or token issued before {@code passwordChangedAt}:
 *       401 {@code UNAUTHORIZED}. Locked account: 401 {@code ACCOUNT_LOCKED}.</li>
 *   <li>Role and {@code mustChangePassword} come from the database row, so locking an account or changing its role
 *       takes effect on the very next request.</li>
 *   <li>Skips {@code POST /api/auth/login}: the frontend always attaches its stored token, even a stale one.</li>
 * </ul>
 * Created with {@code new} in {@code SecurityConfig}, not as a bean: a bean would also be registered by Boot as a
 * container-level filter and run twice.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final UserAccountRepository userAccountRepository;
    private final ApiErrorWriter apiErrorWriter;
    private final Clock clock;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            UserAccountRepository userAccountRepository,
            ApiErrorWriter apiErrorWriter,
            Clock clock
    ) {
        this.jwtService = jwtService;
        this.userAccountRepository = userAccountRepository;
        this.apiErrorWriter = apiErrorWriter;
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return "POST".equalsIgnoreCase(request.getMethod())
                && "/api/auth/login".equals(RequestPaths.pathWithinApplication(request));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(BEARER_PREFIX.length()).trim();
        Optional<TokenClaims> claimsOpt = jwtService.parseClaims(token);
        if (claimsOpt.isEmpty()) {
            apiErrorWriter.write(
                    response,
                    HttpStatus.UNAUTHORIZED,
                    "UNAUTHORIZED",
                    "Phiên đăng nhập không hợp lệ hoặc đã hết hạn"
            );
            return;
        }
        TokenClaims claims = claimsOpt.get();

        Optional<UserAccount> accountOpt;
        try {
            accountOpt = userAccountRepository.findById(claims.userId());
        } catch (DataAccessException ex) {
            // Must not escape the chain: a database outage has to reach the client as 500, never as 401,
            // which the frontend treats as "logged out".
            log.error("Account lookup failed while authenticating a request", ex);
            apiErrorWriter.write(
                    response,
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "INTERNAL_ERROR",
                    "Đã có lỗi xảy ra, vui lòng thử lại sau"
            );
            return;
        }
        if (accountOpt.isEmpty()) {
            apiErrorWriter.write(
                    response,
                    HttpStatus.UNAUTHORIZED,
                    "UNAUTHORIZED",
                    "Phiên đăng nhập không hợp lệ hoặc đã hết hạn"
            );
            return;
        }

        UserAccount account = accountOpt.get();
        if (isRevokedByPasswordChange(claims, account)) {
            apiErrorWriter.write(
                    response,
                    HttpStatus.UNAUTHORIZED,
                    "UNAUTHORIZED",
                    "Phiên đăng nhập không hợp lệ hoặc đã hết hạn"
            );
            return;
        }

        if (account.getStatus() == AccountStatus.LOCKED) {
            apiErrorWriter.write(
                    response,
                    HttpStatus.UNAUTHORIZED,
                    "ACCOUNT_LOCKED",
                    "Tài khoản đã bị khóa"
            );
            return;
        }

        CurrentUser principal = new CurrentUser(
                account.getId(),
                account.getUsername(),
                account.getRole().name(),
                account.isMustChangePassword()
        );
        List<SimpleGrantedAuthority> authorities = List.of(
                new SimpleGrantedAuthority("ROLE_" + account.getRole().name())
        );
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(principal, null, authorities);
        SecurityContextHolder.getContext().setAuthentication(authentication);

        filterChain.doFilter(request, response);
    }

    private boolean isRevokedByPasswordChange(TokenClaims claims, UserAccount account) {
        LocalDateTime passwordChangedAt = account.getPasswordChangedAt();
        if (passwordChangedAt == null) {
            return false;
        }
        Instant changedAt = passwordChangedAt.truncatedTo(ChronoUnit.SECONDS)
                .atZone(clock.getZone())
                .toInstant();
        return claims.issuedAt().isBefore(changedAt);
    }
}
