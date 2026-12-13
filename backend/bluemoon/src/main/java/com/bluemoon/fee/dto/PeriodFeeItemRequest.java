package com.bluemoon.fee.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Single fee change entry inside {@link UpdatePeriodFeesRequest}.
 * {@code action} defaults to {@link PeriodFeeAction#UPDATE} when omitted.
 * For {@code UPDATE}, when {@code overrideUnitPrice} is {@code null}, a newly attached fee uses
 * the fee type's current {@code unitPrice} and an already-attached fee keeps its existing override price.
 * For {@code DELETE}, {@code overrideUnitPrice} is ignored.
 */
public record PeriodFeeItemRequest(
        @NotNull(message = "Mã loại phí không được để trống")
        Long feeTypeId,

        @Min(value = 0, message = "Đơn giá áp dụng không được âm")
        Long overrideUnitPrice,

        PeriodFeeAction action
) {
    public PeriodFeeAction effectiveAction() {
        return action != null ? action : PeriodFeeAction.UPDATE;
    }
}
