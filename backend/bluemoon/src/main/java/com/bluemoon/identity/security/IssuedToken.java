package com.bluemoon.identity.security;

import java.time.LocalDateTime;

/**
 * A signed JWT and its expiry time in Vietnam time.
 */
public record IssuedToken(String token, LocalDateTime expiresAt) {
}
