package com.bluemoon.fee.controller;

import com.bluemoon.common.web.PageResponse;
import com.bluemoon.fee.api.PeriodStatus;
import com.bluemoon.fee.api.PeriodType;
import com.bluemoon.fee.dto.CollectionPeriodResponse;
import com.bluemoon.fee.dto.CreateCollectionPeriodRequest;
import com.bluemoon.fee.dto.PeriodFeeResponse;
import com.bluemoon.fee.dto.UpdateCollectionPeriodRequest;
import com.bluemoon.fee.dto.UpdatePeriodFeesRequest;
import com.bluemoon.fee.service.CollectionPeriodService;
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
import java.util.List;
import java.util.Locale;

/**
 * REST endpoints for collection periods and their assigned fees ({@code /api/periods}).
 * Publishing and closing a period live in {@code billing}.
 */
@RestController
@RequestMapping(value = "/api/periods", produces = MediaType.APPLICATION_JSON_VALUE)
public class CollectionPeriodController {

    private final CollectionPeriodService collectionPeriodService;

    public CollectionPeriodController(CollectionPeriodService collectionPeriodService) {
        this.collectionPeriodService = collectionPeriodService;
    }

    @InitBinder
    void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(PeriodType.class, new PropertyEditorSupport() {
            @Override
            public void setAsText(String text) {
                if (text == null || text.isBlank()) {
                    setValue(null);
                    return;
                }
                setValue(PeriodType.valueOf(text.trim().toUpperCase(Locale.ROOT)));
            }
        });
        binder.registerCustomEditor(PeriodStatus.class, new PropertyEditorSupport() {
            @Override
            public void setAsText(String text) {
                if (text == null || text.isBlank()) {
                    setValue(null);
                    return;
                }
                setValue(PeriodStatus.valueOf(text.trim().toUpperCase(Locale.ROOT)));
            }
        });
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public PageResponse<CollectionPeriodResponse> list(
            @RequestParam(required = false) PeriodType type,
            @RequestParam(required = false) PeriodStatus status,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        return collectionPeriodService.list(type, status, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public CollectionPeriodResponse getById(@PathVariable Long id) {
        return collectionPeriodService.getById(id);
    }

    @GetMapping("/{id}/fees")
    @PreAuthorize("isAuthenticated()")
    public List<PeriodFeeResponse> getFees(@PathVariable Long id) {
        return collectionPeriodService.getFees(id);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<CollectionPeriodResponse> create(
            @Valid @RequestBody CreateCollectionPeriodRequest request
    ) {
        CollectionPeriodResponse created = collectionPeriodService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PatchMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public CollectionPeriodResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCollectionPeriodRequest request
    ) {
        return collectionPeriodService.update(id, request);
    }

    @PatchMapping(value = "/{id}/fees", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public List<PeriodFeeResponse> updateFees(
            @PathVariable Long id,
            @Valid @RequestBody UpdatePeriodFeesRequest request
    ) {
        return collectionPeriodService.updateFees(id, request);
    }
}
