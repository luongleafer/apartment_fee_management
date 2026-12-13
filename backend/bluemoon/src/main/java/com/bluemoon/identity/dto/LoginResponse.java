package com.bluemoon.identity.dto;

import java.time.LocalDateTime;

/**
 * Authentication result returned on login and password change: the JWT, its expiry (Vietnam time) and a summary of
 * the account.
 */
public record LoginResponse(
        String token,
        LocalDateTime expiresAt,
        UserSummary user
) {
}
