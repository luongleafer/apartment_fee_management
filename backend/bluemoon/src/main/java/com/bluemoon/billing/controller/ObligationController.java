package com.bluemoon.billing.controller;

import com.bluemoon.billing.dto.ObligationResponse;
import com.bluemoon.billing.entity.ObligationStatus;
import com.bluemoon.billing.service.ObligationService;
import com.bluemoon.common.web.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.beans.PropertyEditorSupport;
import java.util.Locale;

/**
 * REST endpoints for querying fee obligations ({@code /api/obligations}, {@code /api/obligations/{id}},
 * and {@code /api/households/{id}/obligations}).
 */
@RestController
@RequestMapping(value = "/api", produces = MediaType.APPLICATION_JSON_VALUE)
public class ObligationController {

    private final ObligationService obligationService;

    public ObligationController(ObligationService obligationService) {
        this.obligationService = obligationService;
    }

    @InitBinder
    void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(ObligationStatus.class, new PropertyEditorSupport() {
            @Override
            public void setAsText(String text) {
                if (text == null || text.isBlank()) {
                    setValue(null);
                    return;
                }
                setValue(ObligationStatus.valueOf(text.trim().toUpperCase(Locale.ROOT)));
            }
        });
    }

    @GetMapping("/obligations")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<ObligationResponse> list(
            @RequestParam(required = false) Long periodId,
            @RequestParam(required = false) Long feeTypeId,
            @RequestParam(required = false) Long apartmentId,
            @RequestParam(required = false) ObligationStatus status,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        return obligationService.list(periodId, feeTypeId, apartmentId, status, pageable);
    }

    @GetMapping("/obligations/{id}")
    @PreAuthorize("isAuthenticated()")
    public ObligationResponse getById(@PathVariable Long id) {
        return obligationService.getById(id);
    }

    @GetMapping("/households/{id}/obligations")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<ObligationResponse> listByHousehold(
            @PathVariable Long id,
            @RequestParam(required = false) Long periodId,
            @RequestParam(required = false) Long feeTypeId,
            @RequestParam(required = false) ObligationStatus status,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        return obligationService.listByHousehold(id, periodId, feeTypeId, status, pageable);
    }
}
