package com.bluemoon.billing.controller;

import com.bluemoon.billing.dto.PublishPeriodResponse;
import com.bluemoon.billing.service.BillingPeriodService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for collection period lifecycle actions owned by {@code billing}
 * ({@code POST /api/periods/{id}/publish} and {@code POST /api/periods/{id}/close}).
 */
@RestController
@RequestMapping(value = "/api/periods", produces = MediaType.APPLICATION_JSON_VALUE)
public class BillingPeriodController {

    private final BillingPeriodService billingPeriodService;

    public BillingPeriodController(BillingPeriodService billingPeriodService) {
        this.billingPeriodService = billingPeriodService;
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public PublishPeriodResponse publish(@PathVariable Long id) {
        return billingPeriodService.publish(id);
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<Void> close(@PathVariable Long id) {
        billingPeriodService.close(id);
        return ResponseEntity.noContent().build();
    }
}
