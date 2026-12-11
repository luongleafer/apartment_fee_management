package com.bluemoon.fee.dto;

import com.bluemoon.fee.api.PeriodType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Request body for {@code POST /api/periods}. New periods always start in {@code DRAFT} status.
 */
public record CreateCollectionPeriodRequest(
        @NotBlank(message = "Tên đợt thu không được để trống")
        @Size(max = 255, message = "Tên đợt thu tối đa 255 ký tự")
        String name,

        @NotNull(message = "Loại đợt thu không được để trống")
        PeriodType type,

        @NotNull(message = "Ngày bắt đầu không được để trống")
        LocalDate startDate,

        @NotNull(message = "Ngày kết thúc không được để trống")
        LocalDate endDate,

        @NotNull(message = "Hạn nộp không được để trống")
        LocalDate paymentDueDate
) {
}
