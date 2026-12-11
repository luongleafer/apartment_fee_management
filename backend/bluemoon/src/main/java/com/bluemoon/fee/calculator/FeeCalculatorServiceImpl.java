package com.bluemoon.fee.calculator;

import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.FeeCalculationInput;
import com.bluemoon.fee.api.FeeCalculationResult;
import com.bluemoon.fee.api.FeeCalculator;
import com.bluemoon.fee.api.FeeCalculatorService;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Registry-backed implementation of {@link FeeCalculatorService} that dispatches to the registered
 * {@link FeeCalculator} bean for each {@link CalcMethod}.
 */
@Service
public class FeeCalculatorServiceImpl implements FeeCalculatorService {

    private final Map<CalcMethod, FeeCalculator> calculators;

    public FeeCalculatorServiceImpl(List<FeeCalculator> calculatorBeans) {
        Map<CalcMethod, FeeCalculator> map = new EnumMap<>(CalcMethod.class);
        for (FeeCalculator calculator : calculatorBeans) {
            CalcMethod method = Objects.requireNonNull(calculator.supportedMethod(), "supportedMethod must not be null");
            if (map.put(method, calculator) != null) {
                throw new IllegalStateException("Duplicate FeeCalculator registered for " + method);
            }
        }
        this.calculators = Map.copyOf(map);
    }

    @Override
    public FeeCalculationResult calculate(CalcMethod method, FeeCalculationInput input) {
        Objects.requireNonNull(method, "method must not be null");
        FeeCalculator calculator = calculators.get(method);
        if (calculator == null) {
            throw new IllegalStateException("No FeeCalculator registered for " + method);
        }
        return calculator.calculate(input);
    }
}
