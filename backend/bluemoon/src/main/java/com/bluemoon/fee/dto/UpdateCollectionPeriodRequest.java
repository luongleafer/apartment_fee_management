package com.bluemoon.fee.dto;

import com.bluemoon.fee.api.PeriodType;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Request body for {@code PATCH /api/periods/{id}}. All fields are optional; omitted ({@code null}) fields are
 * unchanged. Status cannot be changed here because lifecycle transitions belong to {@code billing}.
 */
public record UpdateCollectionPeriodRequest(
        @Pattern(regexp = ".*\\S.*", message = "Tên đợt thu không được để trống")
        @Size(max = 255, message = "Tên đợt thu tối đa 255 ký tự")
        String name,

        PeriodType type,

        LocalDate startDate,

        LocalDate endDate,

        LocalDate paymentDueDate
) {
}
