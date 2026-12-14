package com.bluemoon.reporting.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Read-only projection of a single obligation row for Excel export.
 */
public record ObligationReportRow(
        long id,
        String periodName,
        String feeTypeName,
        String apartmentCode,
        long unitPrice,
        BigDecimal quantity,
        long amountDue,
        long amountPaid,
        LocalDate paymentDueDate,
        String periodStatus
) {
    public long amountRemaining() {
        return amountDue - amountPaid;
    }

    public ObligationFilterStatus computeStatus() {
        if (amountPaid == 0L) {
            return ObligationFilterStatus.UNPAID;
        }
        if (amountPaid < amountDue) {
            return ObligationFilterStatus.PARTIAL;
        }
        return ObligationFilterStatus.PAID;
    }

    public boolean isOverdue(LocalDate today) {
        return amountPaid < amountDue
                && paymentDueDate != null
                && paymentDueDate.isBefore(today)
                && !"DRAFT".equals(periodStatus);
    }
}
