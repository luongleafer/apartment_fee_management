package com.bluemoon.reporting.dto;

import java.time.LocalDateTime;

/**
 * Read-only projection of a single valid payment row for Excel export.
 */
public record PaymentReportRow(
        long id,
        long apartmentId,
        String apartmentCode,
        String periodName,
        String feeTypeName,
        long amount,
        String method,
        String payerName,
        LocalDateTime paidAt,
        String collectorName,
        String note
) {
}
