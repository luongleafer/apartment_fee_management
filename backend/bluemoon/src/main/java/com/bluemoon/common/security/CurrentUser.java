package com.bluemoon.common.security;

/**
 * The authenticated account, stored as the Spring Security principal by {@code JwtAuthenticationFilter}.
 * Built from the database row on every request, not from token claims.
 * <p>{@code role} is a plain string ({@code ADMIN|ACCOUNTANT|STAFF}) so that {@code common} does not depend on
 * the {@code identity} module (dependency rule 5 in 02-architecture.md).
 */
public record CurrentUser(Long id, String username, String role, boolean mustChangePassword) {
}
