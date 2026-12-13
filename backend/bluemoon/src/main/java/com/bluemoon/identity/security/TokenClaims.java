package com.bluemoon.identity.security;

import java.time.Instant;

/**
 * Verified claims extracted from a signed access token: account id ({@code uid}) and issuance instant ({@code iat},
 * truncated to whole seconds).
 */
public record TokenClaims(long userId, Instant issuedAt) {
}
