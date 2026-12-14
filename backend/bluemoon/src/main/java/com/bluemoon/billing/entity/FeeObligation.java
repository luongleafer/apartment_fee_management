package com.bluemoon.billing.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Mandatory fee obligation generated for an apartment when a collection period is published (table {@code fee_obligation}).
 * Snapshots {@code householdId}, {@code unitPrice}, and {@code quantity} at publish time; references to other modules
 * are stored as scalar ids rather than cross-module entity associations.
 */
@Entity
@Table(name = "fee_obligation")
@Getter
@Setter
@NoArgsConstructor
public class FeeObligation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "period_id", nullable = false)
    private Long periodId;

    @Column(name = "fee_type_id", nullable = false)
    private Long feeTypeId;

    @Column(name = "apartment_id", nullable = false)
    private Long apartmentId;

    @Column(name = "household_id")
    private Long householdId;

    @Column(name = "unit_price", nullable = false)
    private long unitPrice;

    @Column(name = "quantity", nullable = false, precision = 8, scale = 2)
    private BigDecimal quantity;

    @Column(name = "amount_due", nullable = false)
    private long amountDue;

    @Column(name = "amount_paid", nullable = false)
    private long amountPaid = 0L;

    public ObligationStatus computeStatus() {
        if (amountPaid <= 0L) {
            return ObligationStatus.UNPAID;
        }
        if (amountPaid < amountDue) {
            return ObligationStatus.PARTIAL;
        }
        return ObligationStatus.PAID;
    }

    public long remainingAmount() {
        return amountDue - amountPaid;
    }
}
