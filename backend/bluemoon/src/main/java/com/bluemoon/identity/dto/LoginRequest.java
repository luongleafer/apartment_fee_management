package com.bluemoon.identity.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Login body. {@code password} has no size constraint on purpose: every failure must return the same
 * {@code BAD_CREDENTIALS} error, including a password over 72 bytes.
 */
public record LoginRequest(
        @NotBlank(message = "Không được để trống") String username,
        @NotBlank(message = "Không được để trống") String password
) {
}
