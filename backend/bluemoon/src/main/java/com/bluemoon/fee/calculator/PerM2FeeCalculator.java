package com.bluemoon.fee.calculator;

import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.FeeCalculationInput;
import com.bluemoon.fee.api.FeeCalculationResult;
import com.bluemoon.fee.api.FeeCalculator;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * {@code PER_M2} calculator: {@code amountDue = round(areaM2 * unitPrice)}.
 */
@Component
public class PerM2FeeCalculator implements FeeCalculator {

    @Override
    public CalcMethod supportedMethod() {
        return CalcMethod.PER_M2;
    }

    @Override
    public FeeCalculationResult calculate(FeeCalculationInput input) {
        Objects.requireNonNull(input, "input must not be null");
        if (input.unitPrice() < 0) {
            throw new IllegalArgumentException("unitPrice must not be negative");
        }
        BigDecimal area = input.areaM2();
        if (area == null || area.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("areaM2 must be non-null and non-negative");
        }
        long amountDue = area.multiply(BigDecimal.valueOf(input.unitPrice()))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();
        return new FeeCalculationResult(amountDue > 0, area, input.unitPrice(), amountDue);
    }
}
