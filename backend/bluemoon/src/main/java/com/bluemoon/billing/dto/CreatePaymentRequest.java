package com.bluemoon.billing.dto;

import com.bluemoon.billing.entity.PaymentMethod;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request body for {@code POST /api/payments}.
 * Blank optional string fields ({@code note}, {@code payerName}) are normalized to {@code null}.
 */
public record CreatePaymentRequest(
        @NotNull(message = "Mã căn hộ không được để trống")
        Long apartmentId,

        @NotNull(message = "Phương thức nộp không được để trống")
        PaymentMethod method,

        @Size(max = 100, message = "Ghi chú tối đa 100 ký tự")
        String note,

        Long obligationId,

        @NotNull(message = "Mã đợt thu không được để trống")
        Long periodId,

        @NotNull(message = "Mã loại phí không được để trống")
        Long feeTypeId,

        @Size(max = 100, message = "Tên người nộp tối đa 100 ký tự")
        String payerName,

        @NotNull(message = "Số tiền nộp không được để trống")
        @Min(value = 1, message = "Số tiền nộp phải lớn hơn 0")
        Long amount
) {
    public CreatePaymentRequest {
        note = normalizeOptional(note);
        payerName = normalizeOptional(payerName);
    }

    private static String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
