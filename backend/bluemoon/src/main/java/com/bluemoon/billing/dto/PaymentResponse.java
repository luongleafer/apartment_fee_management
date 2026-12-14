package com.bluemoon.billing.dto;

import com.bluemoon.billing.entity.PaymentMethod;
import com.bluemoon.billing.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Response body for {@code POST /api/payments} and {@code GET /api/payments/{id}}.
 */
public record PaymentResponse(
        Long id,
        PaymentStatus status,
        String note,
        PaymentMethod method,
        long amount,
        LocalDateTime paidAt,
        String payerName,
        PaidFor paidFor,
        CollectedBy collectedBy,
        String cancelReason
) {

    public record PaidFor(
            ObligationSummary obligation,
            ApartmentSummary apartment,
            Long householdId,
            FeeTypeSummary feeType,
            CollectionPeriodSummary collectionPeriod
    ) {
    }

    public record ObligationSummary(
            Long id,
            long unitPrice,
            BigDecimal quantity,
            long amountDue
    ) {
    }

    public record ApartmentSummary(
            Long id,
            String code
    ) {
    }

    public record FeeTypeSummary(
            Long id,
            String name
    ) {
    }

    public record CollectionPeriodSummary(
            Long id,
            String name
    ) {
    }

    public record CollectedBy(
            Long id,
            String fullName
    ) {
    }
}
