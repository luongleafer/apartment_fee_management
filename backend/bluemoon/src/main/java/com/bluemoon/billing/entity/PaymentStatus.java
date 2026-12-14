package com.bluemoon.billing.entity;

/**
 * Lifecycle status of a recorded payment. Payments are never deleted or edited; only cancelled by an ADMIN.
 */
public enum PaymentStatus {
    VALID,
    CANCELLED
}
