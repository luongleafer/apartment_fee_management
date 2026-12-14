package com.bluemoon.residence.controller;

import com.bluemoon.common.web.PageResponse;
import com.bluemoon.residence.dto.HouseholdDetailResponse;
import com.bluemoon.residence.dto.HouseholdResponse;
import com.bluemoon.residence.service.HouseholdService;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for households ({@code /api/households}).
 */
@RestController
@RequestMapping(value = "/api/households", produces = MediaType.APPLICATION_JSON_VALUE)
public class HouseholdController {

    private final HouseholdService householdService;

    public HouseholdController(HouseholdService householdService) {
        this.householdService = householdService;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public PageResponse<HouseholdResponse> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long apartmentId,
            @RequestParam(required = false) Boolean active,
            Pageable pageable
    ) {
        return householdService.list(keyword, apartmentId, active, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public HouseholdDetailResponse get(@PathVariable Long id) {
        return householdService.get(id);
    }
}
