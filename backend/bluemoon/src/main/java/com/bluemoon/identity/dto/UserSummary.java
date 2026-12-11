package com.bluemoon.identity.dto;

import com.bluemoon.identity.entity.Role;

/**
 * Account summary returned with a token; never contains the password hash.
 */
public record UserSummary(
        Long id,
        String username,
        String fullName,
        Role role,
        boolean mustChangePassword
) {
}
