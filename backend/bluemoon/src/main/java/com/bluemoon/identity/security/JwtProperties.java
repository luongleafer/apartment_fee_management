package com.bluemoon.identity.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * {@code app.jwt.secret} (base64, at least 256 bits, from {@code JWT_SECRET}) and {@code app.jwt.expiration} (default 8h).
 */
@ConfigurationProperties("app.jwt")
public record JwtProperties(String secret, Duration expiration) {
}
