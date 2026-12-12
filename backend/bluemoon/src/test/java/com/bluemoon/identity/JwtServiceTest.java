package com.bluemoon.identity;

import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.security.IssuedToken;
import com.bluemoon.identity.security.JwtProperties;
import com.bluemoon.identity.security.JwtService;
import com.bluemoon.identity.security.TokenClaims;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Date;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-12-09T10:00:00Z"),
            ZoneId.of("Asia/Ho_Chi_Minh")
    );

    private static final byte[] KEY_64_BYTES = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
            .getBytes(StandardCharsets.UTF_8);

    private final JwtService jwtService = new JwtService(
            new JwtProperties(Base64.getEncoder().encodeToString(KEY_64_BYTES), Duration.ofHours(8)),
            FIXED_CLOCK
    );
    private final SecretKey signingKey = Keys.hmacShaKeyFor(KEY_64_BYTES);

    @Test
    void rejectsFloatingPointUid() {
        String token = Jwts.builder()
                .subject("admin")
                .claim("uid", 1.9d)
                .claim("role", "ADMIN")
                .issuedAt(Date.from(FIXED_CLOCK.instant()))
                .expiration(Date.from(FIXED_CLOCK.instant().plusSeconds(3600)))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();

        assertTrue(jwtService.parseUserId(token).isEmpty());
    }

    @Test
    void rejectsOverflowingBigIntegerUid() {
        BigInteger overflow = BigInteger.ONE.shiftLeft(64).add(BigInteger.ONE);
        String token = Jwts.builder()
                .subject("admin")
                .claim("uid", overflow)
                .claim("role", "ADMIN")
                .issuedAt(Date.from(FIXED_CLOCK.instant()))
                .expiration(Date.from(FIXED_CLOCK.instant().plusSeconds(3600)))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();

        assertTrue(jwtService.parseUserId(token).isEmpty());
    }

    @Test
    void rejectsNonPositiveUid() {
        for (long badId : new long[]{0L, -1L}) {
            String token = Jwts.builder()
                    .subject("admin")
                    .claim("uid", badId)
                    .claim("role", "ADMIN")
                    .issuedAt(Date.from(FIXED_CLOCK.instant()))
                    .expiration(Date.from(FIXED_CLOCK.instant().plusSeconds(3600)))
                    .signWith(signingKey, Jwts.SIG.HS256)
                    .compact();

            assertTrue(jwtService.parseUserId(token).isEmpty());
        }
    }

    @Test
    void rejectsHs512TokenEvenWith64ByteKey() {
        String token = Jwts.builder()
                .subject("admin")
                .claim("uid", 42L)
                .claim("role", "ADMIN")
                .issuedAt(Date.from(FIXED_CLOCK.instant()))
                .expiration(Date.from(FIXED_CLOCK.instant().plusSeconds(3600)))
                .signWith(signingKey, Jwts.SIG.HS512)
                .compact();

        assertTrue(jwtService.parseUserId(token).isEmpty());
    }

    @Test
    void acceptsValidHs256IntegerAndLongUid() {
        String intToken = Jwts.builder()
                .subject("u1")
                .claim("uid", 1)
                .issuedAt(Date.from(FIXED_CLOCK.instant()))
                .expiration(Date.from(FIXED_CLOCK.instant().plusSeconds(3600)))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();

        String longToken = Jwts.builder()
                .subject("u2")
                .claim("uid", Long.MAX_VALUE)
                .issuedAt(Date.from(FIXED_CLOCK.instant()))
                .expiration(Date.from(FIXED_CLOCK.instant().plusSeconds(3600)))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();

        assertEquals(Optional.of(1L), jwtService.parseUserId(intToken));
        assertEquals(Optional.of(Long.MAX_VALUE), jwtService.parseUserId(longToken));
    }

    @Test
    void parseClaimsReturnsUidAndWholeSecondIssuedAt() {
        UserAccount account = new UserAccount();
        account.setId(7L);
        account.setUsername("staff07");
        account.setRole(Role.STAFF);

        Instant issuedAt = Instant.parse("2026-12-09T10:00:00.789Z");
        IssuedToken issued = jwtService.issue(account, issuedAt);

        Optional<TokenClaims> claims = jwtService.parseClaims(issued.token());
        assertEquals(Optional.of(new TokenClaims(7L, Instant.parse("2026-12-09T10:00:00Z"))), claims);
    }

    @Test
    void parseClaimsRejectsMissingIatExpiredTamperedAndWrongAlgorithm() {
        String missingIat = Jwts.builder()
                .subject("admin")
                .claim("uid", 5L)
                .expiration(Date.from(FIXED_CLOCK.instant().plusSeconds(3600)))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
        assertTrue(jwtService.parseClaims(missingIat).isEmpty());
        assertTrue(jwtService.parseUserId(missingIat).isEmpty());

        String expired = Jwts.builder()
                .subject("admin")
                .claim("uid", 5L)
                .issuedAt(Date.from(FIXED_CLOCK.instant().minusSeconds(7200)))
                .expiration(Date.from(FIXED_CLOCK.instant().minusSeconds(1)))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
        assertTrue(jwtService.parseClaims(expired).isEmpty());

        String valid = Jwts.builder()
                .subject("admin")
                .claim("uid", 5L)
                .issuedAt(Date.from(FIXED_CLOCK.instant()))
                .expiration(Date.from(FIXED_CLOCK.instant().plusSeconds(3600)))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
        String[] parts = valid.split("\\.");
        String forgedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"admin\",\"uid\":99}".getBytes(StandardCharsets.UTF_8));
        assertTrue(jwtService.parseClaims(parts[0] + "." + forgedPayload + "." + parts[2]).isEmpty());

        String wrongAlg = Jwts.builder()
                .subject("admin")
                .claim("uid", 5L)
                .issuedAt(Date.from(FIXED_CLOCK.instant()))
                .expiration(Date.from(FIXED_CLOCK.instant().plusSeconds(3600)))
                .signWith(signingKey, Jwts.SIG.HS512)
                .compact();
        assertTrue(jwtService.parseClaims(wrongAlg).isEmpty());
    }

    @Test
    void issueWithExplicitIssuedAtWritesGivenIatAndExp() {
        UserAccount account = new UserAccount();
        account.setId(12L);
        account.setUsername("kt12");
        account.setRole(Role.ACCOUNTANT);

        Instant explicitIssuedAt = Instant.parse("2026-12-09T09:15:30.999Z");
        IssuedToken issued = jwtService.issue(account, explicitIssuedAt);

        Claims rawClaims = Jwts.parser()
                .verifyWith(signingKey)
                .clock(() -> Date.from(FIXED_CLOCK.instant()))
                .build()
                .parseSignedClaims(issued.token())
                .getPayload();

        Instant expectedIat = Instant.parse("2026-12-09T09:15:30Z");
        Instant expectedExp = expectedIat.plus(Duration.ofHours(8));
        assertEquals(expectedIat, rawClaims.getIssuedAt().toInstant());
        assertEquals(expectedExp, rawClaims.getExpiration().toInstant());
        assertEquals(LocalDateTime.ofInstant(expectedExp, ZoneId.of("Asia/Ho_Chi_Minh")), issued.expiresAt());
    }
}
