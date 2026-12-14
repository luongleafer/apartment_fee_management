package com.bluemoon.identity.dto;

import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;

import java.time.LocalDateTime;

/**
 * Profile of the current account ({@code GET /api/me}, {@code PUT /api/me}); never contains the password hash.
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

    public static MeResponse from(UserAccount account) {
        return new MeResponse(
                account.getId(),
                account.getUsername(),
                account.getFullName(),
                account.getEmail(),
                account.getPhone(),
                account.getRole(),
                account.isMustChangePassword(),
                account.getLastLoginAt()
        );
    }
}
