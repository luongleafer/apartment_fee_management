package com.bluemoon.residence.controller;

import com.bluemoon.residence.dto.OwnerRequest;
import com.bluemoon.residence.dto.OwnerResponse;
import com.bluemoon.residence.dto.UpdateOwnerRequest;
import com.bluemoon.residence.service.ApartmentOwnerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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

import java.util.List;

/**
 * REST endpoints for apartment owners ({@code /api/apartments/{id}/owners}, {@code /api/apartment-owners/{id}}).
 */
@RestController
@RequestMapping(value = "/api", produces = MediaType.APPLICATION_JSON_VALUE)
public class ApartmentOwnerController {

    private final ApartmentOwnerService apartmentOwnerService;

    public ApartmentOwnerController(ApartmentOwnerService apartmentOwnerService) {
        this.apartmentOwnerService = apartmentOwnerService;
    }

    @GetMapping("/apartments/{id}/owners")
    @PreAuthorize("isAuthenticated()")
    public List<OwnerResponse> list(
            @PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean current
    ) {
        return apartmentOwnerService.list(id, current);
    }

    @PostMapping("/apartments/{id}/owners")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public OwnerResponse add(
            @PathVariable Long id,
            @Valid @RequestBody OwnerRequest request
    ) {
        return apartmentOwnerService.add(id, request);
    }

    @PutMapping("/apartment-owners/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public OwnerResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateOwnerRequest request
    ) {
        return apartmentOwnerService.update(id, request);
    }
}
