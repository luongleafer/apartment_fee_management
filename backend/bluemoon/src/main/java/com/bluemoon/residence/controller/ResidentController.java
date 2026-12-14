package com.bluemoon.residence.controller;

import com.bluemoon.common.web.PageResponse;
import com.bluemoon.residence.dto.ResidenceChangeResponse;
import com.bluemoon.residence.dto.ResidentResponse;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.entity.ResidentStatus;
import com.bluemoon.residence.service.ResidentService;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST endpoints for residents and residence change history ({@code /api/residents}).
 */
@RestController
@RequestMapping(value = "/api", produces = MediaType.APPLICATION_JSON_VALUE)
public class ResidentController {

    private final ResidentService residentService;

    public ResidentController(ResidentService residentService) {
        this.residentService = residentService;
    }

    @GetMapping("/residents")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<ResidentResponse> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long householdId,
            @RequestParam(required = false) Long apartmentId,
            @RequestParam(required = false) ResidentStatus status,
            @RequestParam(required = false) ResidenceType residenceType,
            Pageable pageable
    ) {
        return residentService.list(keyword, householdId, apartmentId, status, residenceType, pageable);
    }

    @GetMapping("/residents/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResidentResponse get(@PathVariable Long id) {
        return residentService.get(id);
    }

    @GetMapping("/residents/{id}/changes")
    @PreAuthorize("isAuthenticated()")
    public List<ResidenceChangeResponse> listChanges(@PathVariable Long id) {
        return residentService.listChanges(id);
    }
}
