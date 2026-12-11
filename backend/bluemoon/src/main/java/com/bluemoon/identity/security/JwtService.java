package com.bluemoon.identity.security;

import com.bluemoon.identity.entity.UserAccount;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Optional;

/**
 * Issues and verifies the access token. Claims: {@code sub} = username, {@code uid} = account id,
 * {@code role}, {@code iat}, {@code exp}; signed with HS256.
 * <p>Verification only answers "which account is this": {@link #parseUserId(String)} returns empty for a bad
 * signature, another algorithm, an expired token or a malformed {@code uid}. Role and status are not trusted from
 * the token; {@code JwtAuthenticationFilter} reads them from the database. Time comes from the {@code Clock} bean.
 */
@Service
public class JwtService {

    private static final int MIN_KEY_BYTES = 32;

    private final SecretKey signingKey;
    private final Duration expiration;
    private final Clock clock;

    public JwtService(JwtProperties props, Clock clock) {
        if (props.secret() == null || props.secret().isBlank()) {
            throw new IllegalStateException("app.jwt.secret must be configured");
        }
        byte[] keyBytes = Decoders.BASE64.decode(props.secret().trim());
        if (keyBytes.length < MIN_KEY_BYTES) {
            throw new IllegalStateException("app.jwt.secret must decode to at least 256 bits (32 bytes)");
        }
        if (props.expiration() == null || props.expiration().isZero() || props.expiration().isNegative()) {
            throw new IllegalStateException("app.jwt.expiration must be positive");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.expiration = props.expiration();
        this.clock = clock;
    }

    public IssuedToken issue(UserAccount account) {
        Instant issuedAt = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAtInstant = issuedAt.plus(expiration);

        String token = Jwts.builder()
                .subject(account.getUsername())
                .claim("uid", account.getId())
                .claim("role", account.getRole().name())
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAtInstant))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();

        LocalDateTime expiresAt = LocalDateTime.ofInstant(expiresAtInstant, clock.getZone())
                .truncatedTo(ChronoUnit.SECONDS);
        return new IssuedToken(token, expiresAt);
    }

    public Optional<Long> parseUserId(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Jws<Claims> jws = Jwts.parser()
                    .verifyWith(signingKey)
                    .clock(() -> Date.from(clock.instant()))
                    .build()
                    .parseSignedClaims(token);
            if (!"HS256".equals(jws.getHeader().getAlgorithm())) {
                return Optional.empty();
            }
            Object rawUid = jws.getPayload().get("uid");
            if (rawUid instanceof Integer i) {
                return i > 0 ? Optional.of(i.longValue()) : Optional.empty();
            }
            if (rawUid instanceof Long l) {
                return l > 0L ? Optional.of(l) : Optional.empty();
            }
            return Optional.empty();
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
