package com.bluemoon.fee.api;

/**
 * Public read view of a fee attached to a collection period, including both default and override unit prices.
 */
public record PeriodFeeInfo(
        Long periodId,
        Long feeTypeId,
        String feeTypeName,
        CalcMethod calcMethod,
        long defaultUnitPrice,
        long overrideUnitPrice,
        boolean feeTypeActive
) {
}
