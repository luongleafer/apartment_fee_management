package com.bluemoon.billing.service;

import com.bluemoon.billing.dto.PublishPeriodResponse;
import com.bluemoon.billing.entity.FeeObligation;
import com.bluemoon.billing.repository.FeeObligationRepository;
import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.FeeCalculationInput;
import com.bluemoon.fee.api.FeeCalculationResult;
import com.bluemoon.fee.api.FeeCalculatorService;
import com.bluemoon.fee.api.FeeQueryService;
import com.bluemoon.fee.api.PeriodFeeInfo;
import com.bluemoon.fee.api.PeriodInfo;
import com.bluemoon.fee.api.PeriodLifecycleService;
import com.bluemoon.fee.api.PeriodStatus;
import com.bluemoon.residence.api.ApartmentQueryService;
import com.bluemoon.residence.api.BillingApartmentDTO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Drives collection period lifecycle transitions owned by {@code billing}:
 * publishing a {@code DRAFT} period (generating {@link FeeObligation} snapshots in a single transaction)
 * and closing an {@code OPEN} period.
 */
@Service
public class BillingPeriodService {

    private final FeeQueryService feeQueryService;
    private final PeriodLifecycleService periodLifecycleService;
    private final FeeCalculatorService feeCalculatorService;
    private final ApartmentQueryService apartmentQueryService;
    private final FeeObligationRepository feeObligationRepository;
    private final Clock clock;

    public BillingPeriodService(
            FeeQueryService feeQueryService,
            PeriodLifecycleService periodLifecycleService,
            FeeCalculatorService feeCalculatorService,
            ApartmentQueryService apartmentQueryService,
            FeeObligationRepository feeObligationRepository,
            Clock clock
    ) {
        this.feeQueryService = feeQueryService;
        this.periodLifecycleService = periodLifecycleService;
        this.feeCalculatorService = feeCalculatorService;
        this.apartmentQueryService = apartmentQueryService;
        this.feeObligationRepository = feeObligationRepository;
        this.clock = clock;
    }

    @Transactional
    public PublishPeriodResponse publish(Long periodId) {
        PeriodInfo period = periodLifecycleService.lockPeriod(periodId);

        if (period.status() != PeriodStatus.DRAFT) {
            throw new ConflictException(
                    "PERIOD_PUBLISHED",
                    "Không thể phát hành đợt thu đã phát hành hoặc đã đóng"
            );
        }

        if (LocalDate.now(clock).isAfter(period.paymentDueDate())) {
            throw new BusinessRuleException(
                    "CANNOT_PUBLISH",
                    "Không thể phát hành đợt thu sau hạn nộp phí"
            );
        }

        List<PeriodFeeInfo> periodFees = feeQueryService.getPeriodFees(periodId);

        boolean hasInactiveFee = periodFees.stream().anyMatch(fee -> !fee.feeTypeActive());
        if (hasInactiveFee) {
            throw new BusinessRuleException(
                    "INACTIVE_FEE_TYPE",
                    "Đợt thu phí chứa loại phí không hợp lệ."
            );
        }

        if (periodFees.isEmpty()) {
            throw new BusinessRuleException(
                    "EMPTY_PERIOD",
                    "Đợt thu phí chưa được thêm loại phí nào."
            );
        }

        boolean needsApartments = periodFees.stream()
                .anyMatch(fee -> fee.calcMethod() == CalcMethod.PER_M2);
        List<BillingApartmentDTO> apartments = needsApartments
                ? apartmentQueryService.getApartmentsForBilling()
                : List.of();

        List<FeeObligation> obligations = new ArrayList<>();
        for (PeriodFeeInfo fee : periodFees) {
            if (fee.calcMethod() != CalcMethod.PER_M2) {
                // VOLUNTARY never generates obligations; PER_VEHICLE and IMPORTED are v2 and skipped in v1.
                continue;
            }
            for (BillingApartmentDTO apartment : apartments) {
                FeeCalculationResult calculated = feeCalculatorService.calculate(
                        CalcMethod.PER_M2,
                        FeeCalculationInput.forArea(apartment.areaM2(), fee.overrideUnitPrice())
                );
                if (!calculated.generatesObligation() || calculated.amountDue() <= 0L) {
                    continue;
                }
                FeeObligation obligation = new FeeObligation();
                obligation.setPeriodId(periodId);
                obligation.setFeeTypeId(fee.feeTypeId());
                obligation.setApartmentId(apartment.apartmentId());
                obligation.setHouseholdId(apartment.activeHouseholdId());
                obligation.setUnitPrice(calculated.unitPrice());
                obligation.setQuantity(calculated.quantity());
                obligation.setAmountDue(calculated.amountDue());
                obligation.setAmountPaid(0L);
                obligations.add(obligation);
            }
        }

        if (!obligations.isEmpty()) {
            feeObligationRepository.saveAll(obligations);
        }

        periodLifecycleService.openPeriod(periodId);
        return new PublishPeriodResponse(periodId, obligations.size());
    }

    @Transactional
    public void close(Long periodId) {
        periodLifecycleService.closePeriod(periodId);
    }
}
