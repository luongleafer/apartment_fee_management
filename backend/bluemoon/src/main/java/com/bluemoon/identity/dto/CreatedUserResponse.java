package com.bluemoon.identity.dto;

import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;

import java.time.LocalDateTime;

/**
 * Flat {@code 201 Created} response of {@code POST /api/admin/users}. Carries the server-generated
 * {@code temporaryPassword} once, or {@code null} when the admin supplied one; redacted in {@link #toString()}.
 */
public record CreatedUserResponse(
        Long id,
        String username,
        String fullName,
        String email,
        String phone,
        Role role,
        AccountStatus status,
        LocalDateTime lastLoginAt,
        LocalDateTime createdAt,
        String temporaryPassword
) {

    public static CreatedUserResponse from(UserAccount account, String generatedPassword) {
        return new CreatedUserResponse(
                account.getId(),
                account.getUsername(),
                account.getFullName(),
                account.getEmail(),
                account.getPhone(),
                account.getRole(),
                account.getStatus(),
                account.getLastLoginAt(),
                account.getCreatedAt(),
                generatedPassword
        );
    }

    @Override
    public String toString() {
        return "CreatedUserResponse[id=" + id
                + ", username=" + username
                + ", fullName=" + fullName
                + ", email=" + email
                + ", phone=" + phone
                + ", role=" + role
                + ", status=" + status
                + ", lastLoginAt=" + lastLoginAt
                + ", createdAt=" + createdAt
                + ", temporaryPassword=[REDACTED]]";
    }
}
