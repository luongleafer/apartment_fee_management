package com.bluemoon.fee.dto;

import com.bluemoon.fee.api.CalcMethod;
import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request body for {@code PATCH /api/fee-types/{id}}.
 * All fields are optional; omitted ({@code null}) fields are unchanged.
 * Accepts either {@code active} or {@code isActive}.
 */
public record UpdateFeeTypeRequest(
        @Pattern(regexp = ".*\\S.*", message = "Tên loại phí không được để trống")
        @Size(max = 100, message = "Tên loại phí tối đa 100 ký tự")
        String name,

        @Min(value = 0, message = "Đơn giá không được âm")
        Long unitPrice,

        CalcMethod calcMethod,

        @JsonAlias("isActive")
        Boolean active
) {
}
