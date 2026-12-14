package com.bluemoon.reporting.dto;

/**
 * Aggregated statistics for valid payments ({@code GET /api/reports/payments}).
 */
public record PaymentReportResponse(
        long paymentCount,
        long paidApartmentCount,
        long totalApartments,
        long totalAmount
) {
}
