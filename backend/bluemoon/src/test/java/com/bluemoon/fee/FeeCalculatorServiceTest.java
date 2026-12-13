package com.bluemoon.fee;

import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.FeeCalculationInput;
import com.bluemoon.fee.api.FeeCalculationResult;
import com.bluemoon.fee.api.FeeCalculatorService;
import com.bluemoon.fee.calculator.FeeCalculatorServiceImpl;
import com.bluemoon.fee.calculator.FixedFeeCalculator;
import com.bluemoon.fee.calculator.ImportedFeeCalculator;
import com.bluemoon.fee.calculator.PerM2FeeCalculator;
import com.bluemoon.fee.calculator.PerVehicleFeeCalculator;
import com.bluemoon.fee.calculator.VoluntaryFeeCalculator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FeeCalculatorServiceTest {

    private final FeeCalculatorService calculatorService = new FeeCalculatorServiceImpl(List.of(
            new PerM2FeeCalculator(),
            new FixedFeeCalculator(),
            new VoluntaryFeeCalculator(),
            new PerVehicleFeeCalculator(),
            new ImportedFeeCalculator()
    ));

    @Test
    void perM2CalculatesAndRoundsHalfUpToIntegerVnd() {
        FeeCalculationResult result = calculatorService.calculate(
                CalcMethod.PER_M2,
                FeeCalculationInput.forArea(new BigDecimal("72.55"), 7000L)
        );
        assertTrue(result.generatesObligation());
        assertEquals(new BigDecimal("72.55"), result.quantity());
        assertEquals(7000L, result.unitPrice());
        assertEquals(507850L, result.amountDue());

        FeeCalculationResult zero = calculatorService.calculate(
                CalcMethod.PER_M2,
                FeeCalculationInput.forArea(new BigDecimal("72.50"), 0L)
        );
        assertFalse(zero.generatesObligation());
        assertEquals(0L, zero.amountDue());
    }

    @Test
    void fixedUsesQuantityOne() {
        FeeCalculationResult result = calculatorService.calculate(
                CalcMethod.FIXED,
                FeeCalculationInput.forFixed(150000L)
        );
        assertTrue(result.generatesObligation());
        assertEquals(BigDecimal.ONE, result.quantity());
        assertEquals(150000L, result.unitPrice());
        assertEquals(150000L, result.amountDue());
    }

    @Test
    void voluntaryNeverGeneratesObligation() {
        FeeCalculationResult result = calculatorService.calculate(
                CalcMethod.VOLUNTARY,
                FeeCalculationInput.forVoluntary()
        );
        assertFalse(result.generatesObligation());
        assertEquals(BigDecimal.ZERO, result.quantity());
        assertEquals(0L, result.unitPrice());
        assertEquals(0L, result.amountDue());
    }

    @Test
    void perVehicleMultipliesCountByUnitPrice() {
        FeeCalculationResult result = calculatorService.calculate(
                CalcMethod.PER_VEHICLE,
                FeeCalculationInput.forVehicles(2, 70000L)
        );
        assertTrue(result.generatesObligation());
        assertEquals(BigDecimal.valueOf(2), result.quantity());
        assertEquals(70000L, result.unitPrice());
        assertEquals(140000L, result.amountDue());

        FeeCalculationResult noVehicles = calculatorService.calculate(
                CalcMethod.PER_VEHICLE,
                FeeCalculationInput.forVehicles(0, 70000L)
        );
        assertFalse(noVehicles.generatesObligation());
    }

    @Test
    void importedUsesOneQuantityAndUnitPrice() {
        FeeCalculationResult result = calculatorService.calculate(
                CalcMethod.IMPORTED,
                FeeCalculationInput.forImported(450000L)
        );
        assertTrue(result.generatesObligation());
        assertEquals(BigDecimal.ONE, result.quantity());
        assertEquals(450000L, result.unitPrice());
        assertEquals(450000L, result.amountDue());

        FeeCalculationResult missing = calculatorService.calculate(
                CalcMethod.IMPORTED,
                new FeeCalculationInput(null, 0, 0L, null)
        );
        assertFalse(missing.generatesObligation());
    }

    @Test
    void rejectsNegativeInputs() {
        assertThrows(IllegalArgumentException.class, () -> calculatorService.calculate(
                CalcMethod.PER_M2,
                FeeCalculationInput.forArea(new BigDecimal("-1"), 7000L)
        ));
        assertThrows(IllegalArgumentException.class, () -> calculatorService.calculate(
                CalcMethod.FIXED,
                FeeCalculationInput.forFixed(-100L)
        ));
        assertThrows(IllegalArgumentException.class, () -> calculatorService.calculate(
                CalcMethod.PER_VEHICLE,
                FeeCalculationInput.forVehicles(-1, 70000L)
        ));
        assertThrows(IllegalArgumentException.class, () -> calculatorService.calculate(
                CalcMethod.IMPORTED,
                FeeCalculationInput.forImported(-1L)
        ));
    }
}
