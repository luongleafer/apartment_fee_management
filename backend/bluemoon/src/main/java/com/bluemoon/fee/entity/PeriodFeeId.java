package com.bluemoon.fee.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

/**
 * Composite primary key {@code (period_id, fee_type_id)} for {@link PeriodFee}.
 */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class PeriodFeeId implements Serializable {

    @Column(name = "period_id", nullable = false)
    private Long periodId;

    @Column(name = "fee_type_id", nullable = false)
    private Long feeTypeId;
}
