package com.bluemoon.support;

import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.identity.security.JwtService;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Component
@Profile("test")
public class TestUsers {

    public static final String DEFAULT_PASSWORD = "Test1234";

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final JwtService jwtService;

    public TestUsers(
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder,
            Clock clock,
            JwtService jwtService
    ) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.jwtService = jwtService;
    }

    public UserAccount create(String username, Role role, AccountStatus status, boolean mustChangePassword) {
        UserAccount account = new UserAccount();
        account.setUsername(username);
        account.setPasswordHash(passwordEncoder.encode(DEFAULT_PASSWORD));
        account.setFullName("User " + username);
        account.setRole(role);
        account.setStatus(status);
        account.setMustChangePassword(mustChangePassword);
        account.setCreatedAt(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));
        return userAccountRepository.save(account);
    }

    public String tokenFor(UserAccount account) {
        return jwtService.issue(account).token();
    }
}
