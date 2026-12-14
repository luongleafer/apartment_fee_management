package com.bluemoon.fee.calculator;

import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.FeeCalculationInput;
import com.bluemoon.fee.api.FeeCalculationResult;
import com.bluemoon.fee.api.FeeCalculator;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * {@code VOLUNTARY} calculator: never generates an obligation when publishing a period.
 */
@Component
public class VoluntaryFeeCalculator implements FeeCalculator {

    @Override
    public CalcMethod supportedMethod() {
        return CalcMethod.VOLUNTARY;
    }

    @Override
    public FeeCalculationResult calculate(FeeCalculationInput input) {
        Objects.requireNonNull(input, "input must not be null");
        return FeeCalculationResult.noObligation();
    }
}
