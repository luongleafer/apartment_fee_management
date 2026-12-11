package com.bluemoon.fee.api;

/**
 * Strategy interface for computing a single fee's obligation for one household.
 * Adding a new {@link CalcMethod} only requires registering another implementation bean.
 */
public interface FeeCalculator {

    CalcMethod supportedMethod();

    FeeCalculationResult calculate(FeeCalculationInput input);
}
