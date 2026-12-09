package com.bluemoon.identity.dto;

import com.bluemoon.identity.entity.Role;

public record UserSummary(
        Long id,
        String username,
        String fullName,
        Role role,
        boolean mustChangePassword
) {
}
