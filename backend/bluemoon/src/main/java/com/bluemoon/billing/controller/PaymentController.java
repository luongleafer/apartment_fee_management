package com.bluemoon.billing.controller;

import com.bluemoon.billing.dto.CancelPaymentRequest;
import com.bluemoon.billing.dto.CreatePaymentRequest;
import com.bluemoon.billing.dto.PaymentResponse;
import com.bluemoon.billing.service.PaymentService;
import com.bluemoon.common.web.PageResponse;
import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.PeriodType;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.beans.PropertyEditorSupport;
import java.net.URI;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * REST endpoints for listing, recording, viewing, and cancelling payments ({@code /api/payments}).
 */
@RestController
@RequestMapping(value = "/api/payments", produces = MediaType.APPLICATION_JSON_VALUE)
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @InitBinder
    void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(PeriodType.class, new PropertyEditorSupport() {
            @Override
            public void setAsText(String text) {
                if (text == null || text.isBlank()) {
                    setValue(null);
                    return;
                }
                setValue(PeriodType.valueOf(text.trim().toUpperCase(Locale.ROOT)));
            }
        });
        binder.registerCustomEditor(CalcMethod.class, new PropertyEditorSupport() {
            @Override
            public void setAsText(String text) {
                if (text == null || text.isBlank()) {
                    setValue(null);
                    return;
                }
                setValue(CalcMethod.valueOf(text.trim().toUpperCase(Locale.ROOT)));
            }
        });
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public PageResponse<PaymentResponse> list(
            @RequestParam(required = false) Long periodId,
            @RequestParam(required = false) PeriodType periodType,
            @RequestParam(required = false) Long feeTypeId,
            @RequestParam(required = false) CalcMethod feeTypeCalcMethod,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime paidFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime paidTo,
            @RequestParam(required = false) Long apartmentId,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        return paymentService.list(
                periodId,
                periodType,
                feeTypeId,
                feeTypeCalcMethod,
                paidFrom,
                paidTo,
                apartmentId,
                pageable
        );
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<PaymentResponse> create(@Valid @RequestBody CreatePaymentRequest request) {
        PaymentResponse created = paymentService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public PaymentResponse getById(@PathVariable Long id) {
        return paymentService.getById(id);
    }

    @PostMapping(value = "/{id}/cancel", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> cancel(
            @PathVariable Long id,
            @Valid @RequestBody CancelPaymentRequest request
    ) {
        paymentService.cancel(id, request);
        return ResponseEntity.noContent().build();
    }
}
