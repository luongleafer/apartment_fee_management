package com.bluemoon.fee.dto;

import com.bluemoon.fee.api.CalcMethod;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Response DTO for a fee type returned by {@code /api/fee-types} endpoints.
 */
public record FeeTypeResponse(
        Long id,
        String name,
        long unitPrice,
        CalcMethod calcMethod,
        @JsonProperty("isActive")
        boolean active
) {
}
