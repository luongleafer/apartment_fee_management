package com.bluemoon.identity;

import com.bluemoon.identity.dto.ChangePasswordRequest;
import com.bluemoon.identity.dto.LoginResponse;
import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.identity.security.JwtProperties;
import com.bluemoon.identity.security.JwtService;
import com.bluemoon.identity.security.TokenClaims;
import com.bluemoon.identity.service.AccountProfileWriter;
import com.bluemoon.identity.service.AccountService;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AccountServiceTest {

    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-12-12T08:00:00.987Z"),
            VIETNAM_ZONE
    );
    private static final byte[] KEY_64_BYTES = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
            .getBytes(StandardCharsets.UTF_8);

    @Test
    void changeOwnPasswordSetsPasswordChangedAtToReturnedTokenIssuedAt() {
        UserAccountRepository repo = mock(UserAccountRepository.class);
        PasswordEncoder encoder = new BCryptPasswordEncoder();
        JwtService jwtService = new JwtService(
                new JwtProperties(Base64.getEncoder().encodeToString(KEY_64_BYTES), Duration.ofHours(8)),
                FIXED_CLOCK
        );

        UserAccount account = new UserAccount();
        account.setId(42L);
        account.setUsername("ketoan01");
        account.setFullName("Nguyễn Văn A");
        account.setRole(Role.ACCOUNTANT);
        account.setStatus(AccountStatus.ACTIVE);
        account.setMustChangePassword(true);
        account.setPasswordHash(encoder.encode("OldPass123"));
        when(repo.findById(42L)).thenReturn(Optional.of(account));

        AccountService accountService = new AccountService(repo, new AccountProfileWriter(repo), encoder, jwtService, FIXED_CLOCK);
        LoginResponse response = accountService.changeOwnPassword(
                42L,
                new ChangePasswordRequest("OldPass123", "BrandNew9")
        );

        Instant expectedInstant = Instant.parse("2026-12-12T08:00:00Z");
        LocalDateTime expectedChangedAt = LocalDateTime.ofInstant(expectedInstant, VIETNAM_ZONE);

        assertEquals(expectedChangedAt, account.getPasswordChangedAt());
        assertFalse(account.isMustChangePassword());
        assertTrue(encoder.matches("BrandNew9", account.getPasswordHash()));
        verify(repo).save(account);

        TokenClaims claims = jwtService.parseClaims(response.token()).orElseThrow();
        assertEquals(42L, claims.userId());
        assertEquals(expectedInstant, claims.issuedAt());
        assertEquals(account.getPasswordChangedAt().atZone(VIETNAM_ZONE).toInstant(), claims.issuedAt());
        assertEquals(LocalDateTime.ofInstant(expectedInstant.plus(Duration.ofHours(8)), VIETNAM_ZONE), response.expiresAt());
        assertEquals(42L, response.user().id());
        assertEquals("ketoan01", response.user().username());
        assertEquals(Role.ACCOUNTANT, response.user().role());
        assertFalse(response.user().mustChangePassword());
    }

    @Test
    void changeOwnPasswordUsesOneInstantForPasswordChangedAtAndTokenIssuedAt() {
        UserAccountRepository repo = mock(UserAccountRepository.class);
        PasswordEncoder encoder = new BCryptPasswordEncoder();
        JwtProperties props = new JwtProperties(
                Base64.getEncoder().encodeToString(KEY_64_BYTES),
                Duration.ofHours(8)
        );
        Clock steppingClock = new SteppingClock(
                Instant.parse("2026-12-12T08:00:00.987Z"),
                VIETNAM_ZONE,
                Duration.ofSeconds(1)
        );
        JwtService issuingJwtService = new JwtService(props, steppingClock);

        UserAccount account = new UserAccount();
        account.setId(43L);
        account.setUsername("ketoan02");
        account.setFullName("Trần Thị B");
        account.setRole(Role.ACCOUNTANT);
        account.setStatus(AccountStatus.ACTIVE);
        account.setMustChangePassword(true);
        account.setPasswordHash(encoder.encode("OldPass123"));
        when(repo.findById(43L)).thenReturn(Optional.of(account));

        AccountService accountService = new AccountService(repo, new AccountProfileWriter(repo), encoder, issuingJwtService, steppingClock);
        LoginResponse response = accountService.changeOwnPassword(
                43L,
                new ChangePasswordRequest("OldPass123", "BrandNew9")
        );

        JwtService verifyingJwtService = new JwtService(
                props,
                Clock.fixed(Instant.parse("2026-12-12T08:00:05Z"), VIETNAM_ZONE)
        );
        TokenClaims claims = verifyingJwtService.parseClaims(response.token()).orElseThrow();
        Instant expectedInstant = Instant.parse("2026-12-12T08:00:00Z");

        assertEquals(expectedInstant, claims.issuedAt());
        assertEquals(account.getPasswordChangedAt().atZone(VIETNAM_ZONE).toInstant(), claims.issuedAt());
        assertEquals(
                LocalDateTime.ofInstant(expectedInstant.plus(Duration.ofHours(8)), VIETNAM_ZONE),
                response.expiresAt()
        );
    }

    @Test
    void changeOwnPasswordConvertsPasswordChangedAtUsingClockZone() {
        ZoneId kiritimatiZone = ZoneId.of("Pacific/Kiritimati");
        Clock kiritimatiClock = Clock.fixed(Instant.parse("2026-12-12T08:00:00.456Z"), kiritimatiZone);

        UserAccountRepository repo = mock(UserAccountRepository.class);
        PasswordEncoder encoder = new BCryptPasswordEncoder();
        JwtService jwtService = new JwtService(
                new JwtProperties(Base64.getEncoder().encodeToString(KEY_64_BYTES), Duration.ofHours(8)),
                kiritimatiClock
        );

        UserAccount account = new UserAccount();
        account.setId(44L);
        account.setUsername("staff_zone");
        account.setFullName("Lê Văn C");
        account.setRole(Role.STAFF);
        account.setStatus(AccountStatus.ACTIVE);
        account.setMustChangePassword(false);
        account.setPasswordHash(encoder.encode("OldPass123"));
        when(repo.findById(44L)).thenReturn(Optional.of(account));

        AccountService accountService = new AccountService(repo, new AccountProfileWriter(repo), encoder, jwtService, kiritimatiClock);
        LoginResponse response = accountService.changeOwnPassword(
                44L,
                new ChangePasswordRequest("OldPass123", "BrandNew9")
        );

        Instant expectedInstant = Instant.parse("2026-12-12T08:00:00Z");
        LocalDateTime expectedChangedAt = LocalDateTime.ofInstant(expectedInstant, kiritimatiZone);
        TokenClaims claims = jwtService.parseClaims(response.token()).orElseThrow();

        assertEquals(expectedChangedAt, account.getPasswordChangedAt());
        assertEquals(expectedInstant, claims.issuedAt());
        assertEquals(account.getPasswordChangedAt().atZone(kiritimatiZone).toInstant(), claims.issuedAt());
        assertEquals(
                LocalDateTime.ofInstant(expectedInstant.plus(Duration.ofHours(8)), kiritimatiZone),
                response.expiresAt()
        );
    }

    private static final class SteppingClock extends Clock {
        private final ZoneId zone;
        private final Duration step;
        private Instant current;

        private SteppingClock(Instant initial, ZoneId zone, Duration step) {
            this.current = initial;
            this.zone = zone;
            this.step = step;
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new SteppingClock(current, zone, step);
        }

        @Override
        public Instant instant() {
            Instant value = current;
            current = current.plus(step);
            return value;
        }
    }
}
