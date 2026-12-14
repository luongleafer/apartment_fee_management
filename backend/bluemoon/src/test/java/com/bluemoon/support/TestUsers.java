package com.bluemoon.support;

import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.identity.security.JwtService;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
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
    private final JdbcTemplate jdbcTemplate;

    public TestUsers(
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder,
            Clock clock,
            JwtService jwtService,
            JdbcTemplate jdbcTemplate
    ) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.jwtService = jwtService;
        this.jdbcTemplate = jdbcTemplate;
    }

    public void deleteAll() {
        jdbcTemplate.update("UPDATE user_account SET created_by = NULL");
        jdbcTemplate.update("DELETE FROM user_account");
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

    public String tokenIssuedInPast(UserAccount account, Duration ago) {
        return jwtService.issue(account, clock.instant().minus(ago)).token();
    }
}
