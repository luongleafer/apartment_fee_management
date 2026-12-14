package com.bluemoon.reporting.dto;

/**
 * System-wide dashboard summary ({@code GET /api/reports/summary}).
 */
public record ReportSummaryResponse(
        PeriodSummary periods,
        ObligationReportResponse obligations,
        PaymentSummary payments
) {
    /** Counts of collection periods grouped by lifecycle status. */
    public record PeriodSummary(
            long total,
            long draft,
            long open,
            long closed
    ) {
    }

    /** Counts and VND totals of payments, splitting valid mandatory and voluntary collections. */
    public record PaymentSummary(
            long validCount,
            long cancelledCount,
            long totalAmount,
            long mandatoryAmount,
            long voluntaryAmount
    ) {
    }
}
