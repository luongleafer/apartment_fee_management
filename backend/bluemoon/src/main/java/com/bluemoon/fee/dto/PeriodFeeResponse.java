package com.bluemoon.fee.dto;

import com.bluemoon.fee.api.CalcMethod;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Response DTO for a fee attached to a collection period ({@code GET/PATCH /api/periods/{id}/fees}).
 * {@code unitPrice} holds the period's overridden unit price rather than the fee type's default price.
 */
public record PeriodFeeResponse(
        Long id,
        String name,
        long unitPrice,
        CalcMethod calcMethod,
        @JsonProperty("isActive")
        boolean active
) {
}
