package com.bluemoon.fee.controller;

import com.bluemoon.common.web.PageResponse;
import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.dto.CreateFeeTypeRequest;
import com.bluemoon.fee.dto.FeeTypeResponse;
import com.bluemoon.fee.dto.UpdateFeeTypeRequest;
import com.bluemoon.fee.service.FeeTypeService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.beans.PropertyEditorSupport;
import java.net.URI;
import java.util.Locale;

/**
 * REST endpoints for fee types ({@code /api/fee-types}).
 * Any authenticated board member can read; only {@code ADMIN} and {@code ACCOUNTANT} can create or update.
 */
@RestController
@RequestMapping(value = "/api/fee-types", produces = MediaType.APPLICATION_JSON_VALUE)
public class FeeTypeController {

    private final FeeTypeService feeTypeService;

    public FeeTypeController(FeeTypeService feeTypeService) {
        this.feeTypeService = feeTypeService;
    }

    @InitBinder
    void initBinder(WebDataBinder binder) {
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
    public PageResponse<FeeTypeResponse> list(
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) CalcMethod calcMethod,
            @RequestParam(required = false) String name,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        return feeTypeService.list(active, calcMethod, name, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public FeeTypeResponse getById(@PathVariable Long id) {
        return feeTypeService.getById(id);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<FeeTypeResponse> create(@Valid @RequestBody CreateFeeTypeRequest request) {
        FeeTypeResponse created = feeTypeService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PatchMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public FeeTypeResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateFeeTypeRequest request
    ) {
        return feeTypeService.update(id, request);
    }
}
