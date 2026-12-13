package com.bluemoon.fee.calculator;

import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.FeeCalculationInput;
import com.bluemoon.fee.api.FeeCalculationResult;
import com.bluemoon.fee.api.FeeCalculator;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * {@code IMPORTED} calculator: uses the provider-supplied {@code importedAmount} for unit price and amount,
 * quantity is set to 1.
 */
@Component
public class ImportedFeeCalculator implements FeeCalculator {

    @Override
    public CalcMethod supportedMethod() {
        return CalcMethod.IMPORTED;
    }

    @Override
    public FeeCalculationResult calculate(FeeCalculationInput input) {
        Objects.requireNonNull(input, "input must not be null");
        Long importedAmount = input.importedAmount();
        if (importedAmount == null) {
            return FeeCalculationResult.noObligation();
        }
        if (importedAmount < 0) {
            throw new IllegalArgumentException("importedAmount must not be negative");
        }
        return new FeeCalculationResult(importedAmount > 0, BigDecimal.ONE, importedAmount, importedAmount);
    }
}
