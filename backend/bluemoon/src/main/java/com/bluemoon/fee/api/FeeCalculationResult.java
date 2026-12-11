package com.bluemoon.fee.api;

import java.math.BigDecimal;

/**
 * Output of a {@link FeeCalculator}: snapshot quantity, unit price, total VND due, and whether an obligation
 * should be generated for the household.
 */
public record FeeCalculationResult(
        boolean generatesObligation,
        BigDecimal quantity,
        long unitPrice,
        long amountDue
) {

    public static FeeCalculationResult noObligation() {
        return new FeeCalculationResult(false, BigDecimal.ZERO, 0L, 0L);
    }
}
