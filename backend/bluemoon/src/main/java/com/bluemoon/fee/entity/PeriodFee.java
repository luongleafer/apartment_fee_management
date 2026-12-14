package com.bluemoon.fee.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Join entity attaching a {@link FeeType} to a {@link CollectionPeriod} with a period-specific
 * {@code unit_price_override} snapshot (table {@code period_fee}).
 */
@Entity
@Table(name = "period_fee")
@Getter
@Setter
@NoArgsConstructor
public class PeriodFee {

    @EmbeddedId
    private PeriodFeeId id = new PeriodFeeId();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("periodId")
    @JoinColumn(name = "period_id", nullable = false)
    private CollectionPeriod period;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("feeTypeId")
    @JoinColumn(name = "fee_type_id", nullable = false)
    private FeeType feeType;

    @Column(name = "unit_price_override", nullable = false)
    private long unitPriceOverride;

    public PeriodFee(CollectionPeriod period, FeeType feeType, long unitPriceOverride) {
        this.id = new PeriodFeeId(period.getId(), feeType.getId());
        this.period = period;
        this.feeType = feeType;
        this.unitPriceOverride = unitPriceOverride;
    }
}
