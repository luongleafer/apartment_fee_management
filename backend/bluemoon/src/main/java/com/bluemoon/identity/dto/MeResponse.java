package com.bluemoon.identity.dto;

import com.bluemoon.identity.entity.Role;

import java.time.LocalDateTime;

/**
 * Profile of the current account ({@code GET /api/me}); never contains the password hash.
 */
public record MeResponse(
        Long id,
        String username,
        String fullName,
        String email,
        String phone,
        Role role,
        boolean mustChangePassword,
        LocalDateTime lastLoginAt
) {
}
