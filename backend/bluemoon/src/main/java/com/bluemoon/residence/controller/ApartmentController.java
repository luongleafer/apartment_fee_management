package com.bluemoon.residence.controller;

import com.bluemoon.common.web.PageResponse;
import com.bluemoon.residence.dto.ApartmentDetailResponse;
import com.bluemoon.residence.dto.ApartmentResponse;
import com.bluemoon.residence.dto.CreateApartmentRequest;
import com.bluemoon.residence.dto.UpdateApartmentRequest;
import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.ApartmentType;
import com.bluemoon.residence.service.ApartmentService;
import com.bluemoon.residence.service.ResidenceExportService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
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
 * REST endpoints for apartments ({@code /api/apartments}).
 */
@RestController
@RequestMapping(value = "/api/apartments", produces = MediaType.APPLICATION_JSON_VALUE)
public class ApartmentController {

    private final ApartmentService apartmentService;
    private final ResidenceExportService residenceExportService;
    private final Clock clock;

    public ApartmentController(
            ApartmentService apartmentService,
            ResidenceExportService residenceExportService,
            Clock clock
    ) {
        this.apartmentService = apartmentService;
        this.residenceExportService = residenceExportService;
        this.clock = clock;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public PageResponse<ApartmentResponse> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer floor,
            @RequestParam(required = false) ApartmentStatus status,
            @RequestParam(required = false) ApartmentType type,
            Pageable pageable
    ) {
        return apartmentService.list(keyword, floor, status, type, pageable);
    }

    @GetMapping("/floors")
    @PreAuthorize("isAuthenticated()")
    public List<Integer> floors() {
        return apartmentService.floors();
    }

    @GetMapping(
            value = "/export",
            produces = {ExportResponses.XLSX_MEDIA_TYPE_VALUE, MediaType.APPLICATION_JSON_VALUE}
    )
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer floor,
            @RequestParam(required = false) ApartmentStatus status,
            @RequestParam(required = false) ApartmentType type,
            @RequestParam(required = false) String format
    ) {
        ExportResponses.requireXlsx(format);
        byte[] content = residenceExportService.exportApartments(keyword, floor, status, type);
        return ExportResponses.xlsx(content, "apartments", clock);
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApartmentDetailResponse get(@PathVariable Long id) {
        return apartmentService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApartmentDetailResponse create(@Valid @RequestBody CreateApartmentRequest request) {
        return apartmentService.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApartmentDetailResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateApartmentRequest request
    ) {
        return apartmentService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public void delete(@PathVariable Long id) {
        apartmentService.delete(id);
    }
}
