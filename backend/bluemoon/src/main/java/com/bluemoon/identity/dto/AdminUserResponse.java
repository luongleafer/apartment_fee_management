package com.bluemoon.identity.dto;

import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;

import java.time.LocalDateTime;

/**
 * Account summary returned by admin account endpoints ({@code GET /api/admin/users},
 * {@code GET /api/admin/users/{id}}, and admin update endpoints); never contains the password hash.
 */
public record AdminUserResponse(
        Long id,
        String username,
        String fullName,
        String email,
        String phone,
        Role role,
        AccountStatus status,
        LocalDateTime lastLoginAt,
        LocalDateTime createdAt
) {

    public static AdminUserResponse from(UserAccount account) {
        return new AdminUserResponse(
                account.getId(),
                account.getUsername(),
                account.getFullName(),
                account.getEmail(),
                account.getPhone(),
                account.getRole(),
                account.getStatus(),
                account.getLastLoginAt(),
                account.getCreatedAt()
        );
    }
}
