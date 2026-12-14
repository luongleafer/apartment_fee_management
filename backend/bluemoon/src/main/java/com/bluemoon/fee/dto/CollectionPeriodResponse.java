package com.bluemoon.fee.dto;

import com.bluemoon.fee.api.PeriodStatus;
import com.bluemoon.fee.api.PeriodType;

import java.time.LocalDate;

/**
 * Response DTO for a collection period returned by {@code /api/periods} endpoints.
 */
public record CollectionPeriodResponse(
        Long id,
        String name,
        PeriodType type,
        LocalDate startDate,
        LocalDate endDate,
        LocalDate paymentDueDate,
        PeriodStatus status
) {
}
