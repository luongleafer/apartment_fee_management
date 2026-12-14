package com.bluemoon.billing.dto;

/**
 * Response body for {@code POST /api/periods/{id}/publish}.
 */
public record PublishPeriodResponse(
        Long periodId,
        int publishedObligations
) {
}
