package com.bluemoon.fee.api;

import java.time.LocalDate;

/**
 * Public read view of a collection period exposed by {@code fee} to other modules.
 */
public record PeriodInfo(
        Long id,
        String name,
        PeriodType type,
        LocalDate startDate,
        LocalDate endDate,
        LocalDate paymentDueDate,
        PeriodStatus status
) {
}
