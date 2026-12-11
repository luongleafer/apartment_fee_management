package com.bluemoon.fee.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Single fee assignment entry inside {@link AddPeriodFeesRequest}.
 * When {@code overrideUnitPrice} is {@code null}, the fee type's current {@code unitPrice} is used.
 */
public record PeriodFeeItemRequest(
        @NotNull(message = "Mã loại phí không được để trống")
        Long feeTypeId,

        @Min(value = 0, message = "Đơn giá áp dụng không được âm")
        Long overrideUnitPrice
) {
}
