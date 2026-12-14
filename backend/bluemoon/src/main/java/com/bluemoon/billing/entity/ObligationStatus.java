package com.bluemoon.billing.entity;

/**
 * Payment completion status derived from {@link FeeObligation#getAmountPaid()} and {@link FeeObligation#getAmountDue()}.
 */
public enum ObligationStatus {
    UNPAID,
    PARTIAL,
    PAID
}
