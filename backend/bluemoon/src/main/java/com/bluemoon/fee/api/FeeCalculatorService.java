package com.bluemoon.fee.api;

/**
 * Dispatches fee calculation to the {@link FeeCalculator} matching {@link CalcMethod}.
 * Public entry point for {@code billing}.
 */
public interface FeeCalculatorService {

    FeeCalculationResult calculate(CalcMethod method, FeeCalculationInput input);
}
