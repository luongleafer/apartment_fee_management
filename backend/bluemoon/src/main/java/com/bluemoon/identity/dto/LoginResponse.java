package com.bluemoon.identity.dto;

import java.time.LocalDateTime;

public record LoginResponse(
        String token,
        LocalDateTime expiresAt,
        UserSummary user
) {
}
