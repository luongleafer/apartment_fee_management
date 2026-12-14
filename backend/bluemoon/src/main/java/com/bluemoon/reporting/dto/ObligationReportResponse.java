package com.bluemoon.reporting.dto;

/**
 * Aggregated counts and VND monetary totals for fee obligations.
 * Shared by {@code GET /api/reports/obligations} and the {@code obligations} block of {@code GET /api/reports/summary}.
 */
public record ObligationReportResponse(
        long totalCount,
        long paidCount,
        long partialCount,
        long unpaidCount,
        long overdueCount,
        long totalAmountDue,
        long totalAmountPaid,
        long totalAmountRemaining,
        long overdueAmountRemaining
) {
}
