package com.bluemoon.billing.dto;

import com.bluemoon.billing.entity.ObligationStatus;
import com.bluemoon.fee.api.PeriodType;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Response body for {@code GET /api/obligations/{id}} and elements of {@code GET /api/obligations}
 * and {@code GET /api/households/{id}/obligations}.
 */
public record ObligationResponse(
        Long id,
        CollectionPeriodSummary collectionPeriod,
        FeeTypeSummary feeType,
        ApartmentSummary apartment,
        Long householdId,
        long unitPrice,
        BigDecimal quantity,
        long amountDue,
        long amountPaid,
        ObligationStatus status
) {

    public record CollectionPeriodSummary(
            Long id,
            String name,
            PeriodType type,
            LocalDate startDate,
            LocalDate endDate,
            LocalDate paymentDueDate
    ) {
    }

    public record FeeTypeSummary(
            Long id,
            String name
    ) {
    }

    public record ApartmentSummary(
            Long id,
            String code
    ) {
    }
}
