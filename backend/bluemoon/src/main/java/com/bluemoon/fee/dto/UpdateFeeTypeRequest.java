package com.bluemoon.fee.dto;

import com.bluemoon.fee.api.CalcMethod;
import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request body for {@code PUT /api/fee-types/{id}}.
 * Accepts either {@code active} or {@code isActive}; when omitted, the existing active flag is preserved.
 */
public record UpdateFeeTypeRequest(
        @NotBlank(message = "Tên loại phí không được để trống")
        @Size(max = 100, message = "Tên loại phí tối đa 100 ký tự")
        String name,

        @NotNull(message = "Đơn giá không được để trống")
        @Min(value = 0, message = "Đơn giá không được âm")
        Long unitPrice,

        @NotNull(message = "Cách tính phí không được để trống")
        CalcMethod calcMethod,

        @JsonAlias("isActive")
        Boolean active
) {
}
