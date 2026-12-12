package com.bluemoon.identity.dto;

import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;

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
    public static UserSummary from(UserAccount account) {
        return new UserSummary(
                account.getId(),
                account.getUsername(),
                account.getFullName(),
                account.getRole(),
                account.isMustChangePassword()
        );
    }
}
