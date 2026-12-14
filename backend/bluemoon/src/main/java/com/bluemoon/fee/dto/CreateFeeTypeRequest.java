package com.bluemoon.fee.dto;

import com.bluemoon.fee.api.CalcMethod;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request body for {@code POST /api/fee-types}.
 */
public record CreateFeeTypeRequest(
        @NotBlank(message = "Tên loại phí không được để trống")
        @Size(max = 100, message = "Tên loại phí tối đa 100 ký tự")
        String name,

        @NotNull(message = "Đơn giá không được để trống")
        @Min(value = 0, message = "Đơn giá không được âm")
        Long unitPrice,

        @NotNull(message = "Cách tính phí không được để trống")
        CalcMethod calcMethod
) {
}
