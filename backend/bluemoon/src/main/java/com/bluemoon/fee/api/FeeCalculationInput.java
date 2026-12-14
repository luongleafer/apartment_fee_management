package com.bluemoon.fee.api;

import java.math.BigDecimal;

/**
 * Parameters passed into a {@link FeeCalculator} so {@code fee} stays independent of {@code residence} and {@code billing}.
 * Monetary amounts are integer VND.
 */
public record FeeCalculationInput(
        BigDecimal areaM2,
        int vehicleCount,
        long unitPrice,
        Long importedAmount
) {

    public static FeeCalculationInput forArea(BigDecimal areaM2, long unitPrice) {
        return new FeeCalculationInput(areaM2, 0, unitPrice, null);
    }

    public static FeeCalculationInput forFixed(long unitPrice) {
        return new FeeCalculationInput(null, 0, unitPrice, null);
    }

    public static FeeCalculationInput forVoluntary() {
        return new FeeCalculationInput(null, 0, 0L, null);
    }

    public static FeeCalculationInput forVehicles(int vehicleCount, long unitPrice) {
        return new FeeCalculationInput(null, vehicleCount, unitPrice, null);
    }

    public static FeeCalculationInput forImported(long importedAmount) {
        return new FeeCalculationInput(null, 0, 0L, importedAmount);
    }
}
