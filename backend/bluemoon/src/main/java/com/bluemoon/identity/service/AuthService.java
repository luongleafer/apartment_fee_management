package com.bluemoon.identity.service;

import com.bluemoon.common.exception.ApiException;
import com.bluemoon.common.validation.ValidPasswordValidator;
import com.bluemoon.identity.dto.LoginRequest;
import com.bluemoon.identity.dto.LoginResponse;
import com.bluemoon.identity.dto.UserSummary;
import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.identity.security.IssuedToken;
import com.bluemoon.identity.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * Login. Every failure that could reveal whether an account exists returns the same
 * 401 {@code BAD_CREDENTIALS}:
 * <ul>
 *   <li>A password over 72 bytes is refused before {@code matches}, which would silently compare only the first 72 bytes.</li>
 *   <li>An unknown username still runs one BCrypt check against a dummy hash, so it takes as long as a wrong password.</li>
 *   <li>{@code LOCKED} is checked only after the password is right, so a guesser cannot learn that an account is locked.</li>
 * </ul>
 */
@Service
public class AuthService {

    private static final String BAD_CREDENTIALS_MESSAGE = "Sai tên đăng nhập hoặc mật khẩu";

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Clock clock;
    private final String dummyPasswordHash;

    public AuthService(
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            Clock clock
    ) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.clock = clock;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        if (ValidPasswordValidator.exceedsMaxBytes(request.password())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", BAD_CREDENTIALS_MESSAGE);
        }

        UserAccount account = userAccountRepository.findByUsername(request.username()).orElse(null);
        if (account == null) {
            passwordEncoder.matches(request.password(), dummyPasswordHash);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", BAD_CREDENTIALS_MESSAGE);
        }

        if (!passwordEncoder.matches(request.password(), account.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", BAD_CREDENTIALS_MESSAGE);
        }

        if (account.getStatus() == AccountStatus.LOCKED) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "ACCOUNT_LOCKED", "Tài khoản đã bị khóa");
        }

        account.setLastLoginAt(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));
        userAccountRepository.save(account);

        IssuedToken issued = jwtService.issue(account);
        UserSummary summary = new UserSummary(
                account.getId(),
                account.getUsername(),
                account.getFullName(),
                account.getRole(),
                account.isMustChangePassword()
        );
        return new LoginResponse(issued.token(), issued.expiresAt(), summary);
    }
}
