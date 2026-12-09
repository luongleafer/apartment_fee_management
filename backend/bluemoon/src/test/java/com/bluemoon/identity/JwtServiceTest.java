package com.bluemoon.identity;

import com.bluemoon.identity.security.JwtProperties;
import com.bluemoon.identity.security.JwtService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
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
}
