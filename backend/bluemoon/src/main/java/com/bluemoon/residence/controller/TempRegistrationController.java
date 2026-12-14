package com.bluemoon.residence.controller;

import com.bluemoon.common.web.PageResponse;
import com.bluemoon.residence.dto.CreateTempAbsenceRequest;
import com.bluemoon.residence.dto.CreateTempResidenceRequest;
import com.bluemoon.residence.dto.TempAbsenceResponse;
import com.bluemoon.residence.dto.TempResidenceResponse;
import com.bluemoon.residence.service.TempRegistrationService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for temporary residence and temporary absence registrations
 * ({@code /api/temp-residences}, {@code /api/temp-absences}).
 */
@RestController
@RequestMapping(value = "/api", produces = MediaType.APPLICATION_JSON_VALUE)
public class TempRegistrationController {

    private final TempRegistrationService tempRegistrationService;

    public TempRegistrationController(TempRegistrationService tempRegistrationService) {
        this.tempRegistrationService = tempRegistrationService;
    }

    @GetMapping("/temp-residences")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<TempResidenceResponse> listTempResidences(
            @RequestParam(required = false) Long residentId,
            @RequestParam(required = false) Long householdId,
            @RequestParam(required = false) Boolean current,
            Pageable pageable
    ) {
        return tempRegistrationService.listTempResidences(residentId, householdId, current, pageable);
    }

    @PostMapping("/temp-residences")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public TempResidenceResponse createTempResidence(@Valid @RequestBody CreateTempResidenceRequest request) {
        return tempRegistrationService.createTempResidence(request);
    }

    @GetMapping("/temp-absences")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<TempAbsenceResponse> listTempAbsences(
            @RequestParam(required = false) Long residentId,
            @RequestParam(required = false) Long householdId,
            @RequestParam(required = false) Boolean current,
            Pageable pageable
    ) {
        return tempRegistrationService.listTempAbsences(residentId, householdId, current, pageable);
    }

    @PostMapping("/temp-absences")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public TempAbsenceResponse createTempAbsence(@Valid @RequestBody CreateTempAbsenceRequest request) {
        return tempRegistrationService.createTempAbsence(request);
    }
}
