package com.bluemoon.fee.calculator;

import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.FeeCalculationInput;
import com.bluemoon.fee.api.FeeCalculationResult;
import com.bluemoon.fee.api.FeeCalculator;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * {@code PER_VEHICLE} calculator: {@code amountDue = vehicleCount * unitPrice}.
 */
@Component
public class PerVehicleFeeCalculator implements FeeCalculator {

    @Override
    public CalcMethod supportedMethod() {
        return CalcMethod.PER_VEHICLE;
    }

    @Override
    public FeeCalculationResult calculate(FeeCalculationInput input) {
        Objects.requireNonNull(input, "input must not be null");
        if (input.unitPrice() < 0) {
            throw new IllegalArgumentException("unitPrice must not be negative");
        }
        if (input.vehicleCount() < 0) {
            throw new IllegalArgumentException("vehicleCount must not be negative");
        }
        long amountDue = Math.multiplyExact((long) input.vehicleCount(), input.unitPrice());
        return new FeeCalculationResult(
                amountDue > 0,
                BigDecimal.valueOf(input.vehicleCount()),
                input.unitPrice(),
                amountDue
        );
    }
}
