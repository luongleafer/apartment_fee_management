package com.bluemoon.identity;

import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.identity.service.AdminBootstrap;
import com.bluemoon.support.TestUsers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.time.Clock;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class AdminBootstrapTest {

    @Autowired
    private AdminBootstrap adminBootstrap;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private Clock clock;

    @Autowired
    private TestUsers testUsers;

    @BeforeEach
    void setUp() {
        userAccountRepository.deleteAll();
    }

    @Test
    void createsAdminWhenNoneExists() throws Exception {
        adminBootstrap.run(new DefaultApplicationArguments());

        List<UserAccount> users = userAccountRepository.findAll();
        assertEquals(1, users.size());

        UserAccount admin = users.get(0);
        assertEquals("admin", admin.getUsername());
        assertEquals("Quản trị viên", admin.getFullName());
        assertEquals(Role.ADMIN, admin.getRole());
        assertEquals(AccountStatus.ACTIVE, admin.getStatus());
        assertTrue(admin.isMustChangePassword());
        assertNotNull(admin.getCreatedAt());
        assertTrue(passwordEncoder.matches("Test1234", admin.getPasswordHash()));
        assertFalse(admin.toString().contains(admin.getPasswordHash()));
    }

    @Test
    void doesNothingWhenAnAdminExists() throws Exception {
        testUsers.create("otheradmin", Role.ADMIN, AccountStatus.ACTIVE, false);

        adminBootstrap.run(new DefaultApplicationArguments());

        List<UserAccount> users = userAccountRepository.findAll();
        assertEquals(1, users.size());
        assertEquals("otheradmin", users.get(0).getUsername());
        assertTrue(userAccountRepository.findByUsername("admin").isEmpty());
    }

    @Test
    void failsFastWhenInitPasswordMissingOrInvalid() {
        List<String> invalidPasswords = List.of(
                "",
                "12345678",
                "a1" + "x".repeat(71),
                "Mậtkhẩu1".repeat(8)
        );

        for (String badPassword : invalidPasswords) {
            AdminBootstrap bootstrap = new AdminBootstrap(userAccountRepository, passwordEncoder, clock, badPassword);
            IllegalStateException ex = assertThrows(
                    IllegalStateException.class,
                    () -> bootstrap.run(new DefaultApplicationArguments())
            );
            assertTrue(ex.getMessage().contains("ADMIN_INIT_PASSWORD"));
        }

        assertEquals(0, userAccountRepository.count());
    }
}
