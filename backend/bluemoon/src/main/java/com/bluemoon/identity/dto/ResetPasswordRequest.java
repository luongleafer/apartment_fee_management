package com.bluemoon.identity.dto;

import com.bluemoon.common.validation.ValidPassword;

/**
 * Optional body of {@code POST /api/admin/users/{id}/reset-password}. All-whitespace values normalize to {@code null}
 * so the server generates a temporary password; non-blank values are preserved without trimming and redacted in
 * {@link #toString()}.
 */
public record ResetPasswordRequest(
        @ValidPassword(optional = true)
        String temporaryPassword
) {

    public ResetPasswordRequest {
        temporaryPassword = (temporaryPassword == null || temporaryPassword.isBlank()) ? null : temporaryPassword;
    }

    @Override
    public String toString() {
        return "ResetPasswordRequest[temporaryPassword=[REDACTED]]";
    }
}
