package com.bluemoon.identity.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "Không được để trống") String username,
        @NotBlank(message = "Không được để trống") String password
) {
}
