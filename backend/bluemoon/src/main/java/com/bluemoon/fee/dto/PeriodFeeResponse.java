package com.bluemoon.fee.dto;

import com.bluemoon.fee.api.CalcMethod;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Response DTO for a fee attached to a collection period ({@code GET/PATCH /api/periods/{id}/fees}).
 * Carries both the fee type's default {@code unitPrice} and the period-specific {@code overrideUnitPrice}.
 */
public record PeriodFeeResponse(
        Long id,
        String name,
        long unitPrice,
        long overrideUnitPrice,
        CalcMethod calcMethod,
        @JsonProperty("isActive")
        boolean active
) {
}
