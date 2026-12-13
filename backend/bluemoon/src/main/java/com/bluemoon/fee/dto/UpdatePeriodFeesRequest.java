package com.bluemoon.fee.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Request body for {@code PATCH /api/periods/{id}/fees}.
 */
public record UpdatePeriodFeesRequest(
        @NotEmpty(message = "Danh sách loại phí không được để trống")
        @Valid
        List<@NotNull(message = "Phần tử loại phí không được để trống") PeriodFeeItemRequest> fees
) {
}
