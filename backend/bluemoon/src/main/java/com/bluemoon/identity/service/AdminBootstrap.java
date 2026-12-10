package com.bluemoon.identity.service;

import com.bluemoon.common.validation.ValidPasswordValidator;
import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * On startup, creates the first {@code admin} account (role ADMIN, {@code mustChangePassword = true}) when no
 * ADMIN exists, with the password from {@code ADMIN_INIT_PASSWORD}. Fails fast if that password is missing or
 * breaks the password rule, so the app never starts without a way to log in. Does nothing once an ADMIN exists.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private final UserAccountRepository repo;
    private final PasswordEncoder encoder;
    private final Clock clock;
    private final String initPassword;

    public AdminBootstrap(
            UserAccountRepository repo,
            PasswordEncoder encoder,
            Clock clock,
            @Value("${app.admin.init-password}") String initPassword
    ) {
        this.repo = repo;
        this.encoder = encoder;
        this.clock = clock;
        this.initPassword = initPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (repo.existsByRole(Role.ADMIN)) {
            return;
        }
        if (!ValidPasswordValidator.isValidPassword(initPassword)) {
            throw new IllegalStateException(
                    "ADMIN_INIT_PASSWORD is missing or invalid: must be at least 8 characters, "
                            + "at most 72 UTF-8 bytes, and contain both letters and digits"
            );
        }

        UserAccount admin = new UserAccount();
        admin.setUsername("admin");
        admin.setPasswordHash(encoder.encode(initPassword));
        admin.setFullName("Quản trị viên");
        admin.setRole(Role.ADMIN);
        admin.setStatus(AccountStatus.ACTIVE);
        admin.setMustChangePassword(true);
        admin.setCreatedAt(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));
        repo.save(admin);
    }
}
