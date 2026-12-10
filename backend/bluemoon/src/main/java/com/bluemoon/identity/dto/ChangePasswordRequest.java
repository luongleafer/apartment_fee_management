package com.bluemoon.identity.dto;

import com.bluemoon.common.validation.ValidPassword;
import jakarta.validation.constraints.NotBlank;

/**
 * Body of {@code PUT /api/me/password}. The new password must follow {@link com.bluemoon.common.validation.ValidPassword}.
 */
public record ChangePasswordRequest(
        @NotBlank(message = "Không được để trống") String currentPassword,
        @ValidPassword String newPassword
) {
}
