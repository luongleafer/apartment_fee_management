package com.bluemoon.identity.controller;

import com.bluemoon.common.web.PageResponse;
import com.bluemoon.identity.dto.AdminUserResponse;
import com.bluemoon.identity.dto.ChangeRoleRequest;
import com.bluemoon.identity.dto.ChangeStatusRequest;
import com.bluemoon.identity.dto.CreateUserRequest;
import com.bluemoon.identity.dto.CreatedUserResponse;
import com.bluemoon.identity.dto.ProfileUpdateRequest;
import com.bluemoon.identity.dto.ResetPasswordRequest;
import com.bluemoon.identity.dto.TemporaryPasswordResponse;
import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.service.AdminUserService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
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

/**
 * Admin account management endpoints under {@code /api/admin/users}. Kept outside {@code /api/auth/**}
 * so {@code MustChangePasswordFilter} enforces password changes before admin actions.
 */
@RestController
@RequestMapping(value = "/api/admin/users", produces = MediaType.APPLICATION_JSON_VALUE)
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<AdminUserResponse> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) AccountStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return adminUserService.list(keyword, role, status, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public AdminUserResponse get(@PathVariable Long id) {
        return adminUserService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public CreatedUserResponse create(@Valid @RequestBody CreateUserRequest request) {
        return adminUserService.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public AdminUserResponse updateProfile(
            @PathVariable Long id,
            @Valid @RequestBody ProfileUpdateRequest request
    ) {
        return adminUserService.updateProfile(id, request);
    }

    @PutMapping("/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    public AdminUserResponse changeRole(
            @PathVariable Long id,
            @Valid @RequestBody ChangeRoleRequest request
    ) {
        return adminUserService.changeRole(id, request);
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public AdminUserResponse changeStatus(
            @PathVariable Long id,
            @Valid @RequestBody ChangeStatusRequest request
    ) {
        return adminUserService.changeStatus(id, request);
    }

    @PostMapping("/{id}/reset-password")
    @PreAuthorize("hasRole('ADMIN')")
    public TemporaryPasswordResponse resetPassword(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) ResetPasswordRequest request
    ) {
        return adminUserService.resetPassword(id, request);
    }
}
