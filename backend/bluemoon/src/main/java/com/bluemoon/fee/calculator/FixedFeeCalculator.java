package com.bluemoon.fee.calculator;

import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.FeeCalculationInput;
import com.bluemoon.fee.api.FeeCalculationResult;
import com.bluemoon.fee.api.FeeCalculator;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * {@code FIXED} calculator: flat {@code unitPrice} per household with {@code quantity = 1}.
 */
@Component
public class FixedFeeCalculator implements FeeCalculator {

    @Override
    public CalcMethod supportedMethod() {
        return CalcMethod.FIXED;
    }

    @Override
    public FeeCalculationResult calculate(FeeCalculationInput input) {
        Objects.requireNonNull(input, "input must not be null");
        if (input.unitPrice() < 0) {
            throw new IllegalArgumentException("unitPrice must not be negative");
        }
        long amountDue = input.unitPrice();
        return new FeeCalculationResult(amountDue > 0, BigDecimal.ONE, amountDue, amountDue);
    }
}
