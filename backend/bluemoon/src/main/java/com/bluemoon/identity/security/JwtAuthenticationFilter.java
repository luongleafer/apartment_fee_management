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
import java.util.List;
import java.util.Optional;

public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final UserAccountRepository userAccountRepository;
    private final ApiErrorWriter apiErrorWriter;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            UserAccountRepository userAccountRepository,
            ApiErrorWriter apiErrorWriter
    ) {
        this.jwtService = jwtService;
        this.userAccountRepository = userAccountRepository;
        this.apiErrorWriter = apiErrorWriter;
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
        Optional<Long> userIdOpt = jwtService.parseUserId(token);
        if (userIdOpt.isEmpty()) {
            apiErrorWriter.write(
                    response,
                    HttpStatus.UNAUTHORIZED,
                    "UNAUTHORIZED",
                    "Phiên đăng nhập không hợp lệ hoặc đã hết hạn"
            );
            return;
        }

        Optional<UserAccount> accountOpt;
        try {
            accountOpt = userAccountRepository.findById(userIdOpt.get());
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
}
