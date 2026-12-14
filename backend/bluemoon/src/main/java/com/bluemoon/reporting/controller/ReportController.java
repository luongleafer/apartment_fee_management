package com.bluemoon.reporting.controller;

import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.PeriodType;
import com.bluemoon.reporting.dto.ObligationFilterStatus;
import com.bluemoon.reporting.dto.ObligationReportResponse;
import com.bluemoon.reporting.dto.PaymentReportResponse;
import com.bluemoon.reporting.dto.ReportSummaryResponse;
import com.bluemoon.reporting.service.ReportExportService;
import com.bluemoon.reporting.service.ReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.beans.PropertyEditorSupport;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * Read-only REST endpoints for dashboard summary, obligation/payment statistics, and Excel exports
 * ({@code /api/reports/**}). Accessible by all authenticated board roles.
 */
@RestController
@RequestMapping(value = "/api/reports", produces = MediaType.APPLICATION_JSON_VALUE)
public class ReportController {

    private final ReportService reportService;
    private final ReportExportService reportExportService;
    private final Clock clock;

    public ReportController(
            ReportService reportService,
            ReportExportService reportExportService,
            Clock clock
    ) {
        this.reportService = reportService;
        this.reportExportService = reportExportService;
        this.clock = clock;
    }

    @InitBinder
    void initBinder(WebDataBinder binder) {
        registerUpperCaseEnumEditor(binder, ObligationFilterStatus.class);
        registerUpperCaseEnumEditor(binder, PeriodType.class);
        registerUpperCaseEnumEditor(binder, CalcMethod.class);
    }

    private static <E extends Enum<E>> void registerUpperCaseEnumEditor(WebDataBinder binder, Class<E> enumType) {
        binder.registerCustomEditor(enumType, new PropertyEditorSupport() {
            @Override
            public void setAsText(String text) {
                if (text == null || text.isBlank()) {
                    setValue(null);
                    return;
                }
                setValue(Enum.valueOf(enumType, text.trim().toUpperCase(Locale.ROOT)));
            }
        });
    }

    @GetMapping("/summary")
    @PreAuthorize("isAuthenticated()")
    public ReportSummaryResponse summary() {
        return reportService.getSummary();
    }

    @GetMapping("/obligations")
    @PreAuthorize("isAuthenticated()")
    public ObligationReportResponse obligations(
            @RequestParam(required = false) Long periodId,
            @RequestParam(required = false) Long feeTypeId,
            @RequestParam(required = false) Long apartmentId,
            @RequestParam(required = false) ObligationFilterStatus status,
            @RequestParam(required = false) Boolean unpaidOnly,
            @RequestParam(required = false) Boolean overdue
    ) {
        return reportService.getObligationReport(
                periodId,
                feeTypeId,
                apartmentId,
                status,
                Boolean.TRUE.equals(unpaidOnly),
                Boolean.TRUE.equals(overdue)
        );
    }

    @GetMapping(
            value = "/obligations/export",
            produces = {ReportExportResponses.XLSX_MEDIA_TYPE_VALUE, MediaType.APPLICATION_JSON_VALUE}
    )
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> exportObligations(
            @RequestParam(required = false) Long periodId,
            @RequestParam(required = false) Long feeTypeId,
            @RequestParam(required = false) Long apartmentId,
            @RequestParam(required = false) ObligationFilterStatus status,
            @RequestParam(required = false) Boolean unpaidOnly,
            @RequestParam(required = false) Boolean overdue,
            @RequestParam(required = false) String format
    ) {
        ReportExportResponses.requireXlsx(format);
        byte[] content = reportExportService.exportObligations(
                periodId,
                feeTypeId,
                apartmentId,
                status,
                Boolean.TRUE.equals(unpaidOnly),
                Boolean.TRUE.equals(overdue)
        );
        return ReportExportResponses.xlsx(content, "obligations", clock);
    }

    @GetMapping("/payments")
    @PreAuthorize("isAuthenticated()")
    public PaymentReportResponse payments(
            @RequestParam(required = false) Long periodId,
            @RequestParam(required = false) PeriodType periodType,
            @RequestParam(required = false) Long feeTypeId,
            @RequestParam(required = false) CalcMethod feeTypeCalcMethod,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime paidFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime paidTo,
            @RequestParam(required = false) Long apartmentId
    ) {
        return reportService.getPaymentReport(
                periodId,
                periodType,
                feeTypeId,
                feeTypeCalcMethod,
                paidFrom,
                paidTo,
                apartmentId
        );
    }

    @GetMapping(
            value = "/payments/export",
            produces = {ReportExportResponses.XLSX_MEDIA_TYPE_VALUE, MediaType.APPLICATION_JSON_VALUE}
    )
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> exportPayments(
            @RequestParam(required = false) Long periodId,
            @RequestParam(required = false) PeriodType periodType,
            @RequestParam(required = false) Long feeTypeId,
            @RequestParam(required = false) CalcMethod feeTypeCalcMethod,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime paidFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime paidTo,
            @RequestParam(required = false) Long apartmentId,
            @RequestParam(required = false) String format
    ) {
        ReportExportResponses.requireXlsx(format);
        byte[] content = reportExportService.exportPayments(
                periodId,
                periodType,
                feeTypeId,
                feeTypeCalcMethod,
                paidFrom,
                paidTo,
                apartmentId
        );
        return ReportExportResponses.xlsx(content, "payments", clock);
    }
}
