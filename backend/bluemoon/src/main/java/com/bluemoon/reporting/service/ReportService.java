package com.bluemoon.reporting.service;

import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.PeriodType;
import com.bluemoon.reporting.dto.ObligationFilterStatus;
import com.bluemoon.reporting.dto.ObligationReportResponse;
import com.bluemoon.reporting.dto.PaymentReportResponse;
import com.bluemoon.reporting.dto.ReportSummaryResponse;
import com.bluemoon.reporting.repository.ReportQueryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Read-only aggregation service for dashboard summaries, obligation reports, and valid payment reports.
 */
@Service
public class ReportService {

    private final ReportQueryRepository repository;
    private final Clock clock;

    public ReportService(ReportQueryRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ReportSummaryResponse getSummary() {
        LocalDate today = LocalDate.now(clock);
        ReportSummaryResponse.PeriodSummary periods = repository.queryPeriodSummary();
        ObligationReportResponse obligations = repository.queryObligationStats(
                null, null, null, null, false, false, today
        );
        ReportSummaryResponse.PaymentSummary payments = repository.queryPaymentSummary();
        return new ReportSummaryResponse(periods, obligations, payments);
    }

    @Transactional(readOnly = true)
    public ObligationReportResponse getObligationReport(
            Long periodId,
            Long feeTypeId,
            Long apartmentId,
            ObligationFilterStatus status,
            boolean unpaidOnly,
            boolean overdue
    ) {
        LocalDate today = LocalDate.now(clock);
        return repository.queryObligationStats(
                periodId, feeTypeId, apartmentId, status, unpaidOnly, overdue, today
        );
    }

    @Transactional(readOnly = true)
    public PaymentReportResponse getPaymentReport(
            Long periodId,
            PeriodType periodType,
            Long feeTypeId,
            CalcMethod feeTypeCalcMethod,
            LocalDateTime paidFrom,
            LocalDateTime paidTo,
            Long apartmentId
    ) {
        validateDateRange(paidFrom, paidTo);
        long totalApartments = repository.countAllApartments();
        return repository.queryPaymentStats(
                periodId, periodType, feeTypeId, feeTypeCalcMethod, paidFrom, paidTo, apartmentId, totalApartments
        );
    }

    static void validateDateRange(LocalDateTime paidFrom, LocalDateTime paidTo) {
        if (paidFrom != null && paidTo != null && paidFrom.isAfter(paidTo)) {
            throw new BusinessRuleException(
                    "INVALID_DATE_RANGE",
                    "Thời điểm bắt đầu phải trước hoặc bằng thời điểm kết thúc"
            );
        }
    }
}
