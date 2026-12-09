package com.bluemoon.identity.dto;

import com.bluemoon.common.validation.ValidPassword;
import jakarta.validation.constraints.NotBlank;

public record ChangePasswordRequest(
        @NotBlank(message = "Không được để trống") String currentPassword,
        @ValidPassword String newPassword
) {
}
