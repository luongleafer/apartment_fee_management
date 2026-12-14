package com.bluemoon.billing.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request body for {@code POST /api/payments/{id}/cancel}.
 */
public record CancelPaymentRequest(
        @NotBlank(message = "Lý do hủy không được để trống")
        @Size(max = 255, message = "Lý do hủy tối đa 255 ký tự")
        String reason
) {
    public CancelPaymentRequest {
        if (reason != null) {
            String trimmed = reason.trim();
            reason = trimmed.isEmpty() ? null : trimmed;
        }
    }
}
