package com.bluemoon.residence.controller;

import com.bluemoon.common.web.PageResponse;
import com.bluemoon.residence.dto.AddResidentRequest;
import com.bluemoon.residence.dto.ResidenceChangeRequest;
import com.bluemoon.residence.dto.ResidenceChangeResponse;
import com.bluemoon.residence.dto.ResidentResponse;
import com.bluemoon.residence.dto.UpdateResidentRequest;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.entity.ResidentStatus;
import com.bluemoon.residence.service.ResidenceChangeService;
import com.bluemoon.residence.service.ResidenceExportService;
import com.bluemoon.residence.service.ResidentService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.util.List;

/**
 * REST endpoints for residents and residence change history ({@code /api/residents}).
 */
@RestController
@RequestMapping(value = "/api", produces = MediaType.APPLICATION_JSON_VALUE)
public class ResidentController {

    private final ResidentService residentService;
    private final ResidenceChangeService residenceChangeService;
    private final ResidenceExportService residenceExportService;
    private final Clock clock;

    public ResidentController(
            ResidentService residentService,
            ResidenceChangeService residenceChangeService,
            ResidenceExportService residenceExportService,
            Clock clock
    ) {
        this.residentService = residentService;
        this.residenceChangeService = residenceChangeService;
        this.residenceExportService = residenceExportService;
        this.clock = clock;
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

    @GetMapping(
            value = "/residents/export",
            produces = {ExportResponses.XLSX_MEDIA_TYPE_VALUE, MediaType.APPLICATION_JSON_VALUE}
    )
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long householdId,
            @RequestParam(required = false) Long apartmentId,
            @RequestParam(required = false) ResidentStatus status,
            @RequestParam(required = false) ResidenceType residenceType,
            @RequestParam(required = false) String format
    ) {
        ExportResponses.requireXlsx(format);
        byte[] content = residenceExportService.exportResidents(
                keyword,
                householdId,
                apartmentId,
                status,
                residenceType
        );
        return ExportResponses.xlsx(content, "residents", clock);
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

    @PostMapping("/households/{id}/residents")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResidentResponse add(
            @PathVariable Long id,
            @Valid @RequestBody AddResidentRequest request
    ) {
        return residentService.add(id, request);
    }

    @PutMapping("/residents/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResidentResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateResidentRequest request
    ) {
        return residentService.update(id, request);
    }

    @PostMapping("/residents/{id}/changes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public List<ResidenceChangeResponse> recordChange(
            @PathVariable Long id,
            @Valid @RequestBody ResidenceChangeRequest request
    ) {
        return residenceChangeService.record(id, request);
    }
}
