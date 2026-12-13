package com.bluemoon.residence.controller;

import com.bluemoon.common.web.PageResponse;
import com.bluemoon.residence.dto.ApartmentDetailResponse;
import com.bluemoon.residence.dto.ApartmentResponse;
import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.ApartmentType;
import com.bluemoon.residence.service.ApartmentService;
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
 * REST endpoints for reading apartments ({@code /api/apartments}).
 */
@RestController
@RequestMapping(value = "/api/apartments", produces = MediaType.APPLICATION_JSON_VALUE)
public class ApartmentController {

    private final ApartmentService apartmentService;

    public ApartmentController(ApartmentService apartmentService) {
        this.apartmentService = apartmentService;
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

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApartmentDetailResponse get(@PathVariable Long id) {
        return apartmentService.get(id);
    }
}
