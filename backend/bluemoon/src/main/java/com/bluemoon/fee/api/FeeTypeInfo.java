package com.bluemoon.fee.api;

/**
 * Public read view of a fee type exposed by {@code fee} to other modules ({@code billing}, {@code reporting}).
 */
public record FeeTypeInfo(
        Long id,
        String name,
        long unitPrice,
        CalcMethod calcMethod,
        boolean active
) {
}
