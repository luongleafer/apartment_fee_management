package com.bluemoon.billing.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * A payment received by the building board for an apartment (table {@code payment}).
 * Links to a {@link FeeObligation} for mandatory fees, or leaves {@code obligationId} null for voluntary contributions.
 * Payments are immutable once created except for cancellation ({@code status = CANCELLED} with {@code cancelReason}).
 */
@Entity
@Table(name = "payment")
@Getter
@Setter
@NoArgsConstructor
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "obligation_id")
    private Long obligationId;

    @Column(name = "period_id", nullable = false)
    private Long periodId;

    @Column(name = "fee_type_id", nullable = false)
    private Long feeTypeId;

    @Column(name = "apartment_id", nullable = false)
    private Long apartmentId;

    @Column(name = "household_id")
    private Long householdId;

    @Column(name = "payer_name", length = 100)
    private String payerName;

    @Column(name = "amount", nullable = false)
    private long amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "method", nullable = false, length = 20)
    private PaymentMethod method;

    @Column(name = "note", length = 100)
    private String note;

    @Column(name = "paid_at", nullable = false)
    private LocalDateTime paidAt;

    @Column(name = "collected_by", nullable = false)
    private Long collectedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PaymentStatus status = PaymentStatus.VALID;

    @Column(name = "cancel_reason", length = 255)
    private String cancelReason;
}
