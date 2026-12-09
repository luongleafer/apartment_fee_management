package com.bluemoon.identity.dto;

import com.bluemoon.identity.entity.Role;

import java.time.LocalDateTime;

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
