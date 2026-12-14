package com.bluemoon.reporting.dto;

/**
 * Filter values for obligation settlement status in reporting queries.
 * Kept local to {@code reporting} so the module does not depend on {@code billing.entity}.
 */
public enum ObligationFilterStatus {
    UNPAID,
    PARTIAL,
    PAID
}
