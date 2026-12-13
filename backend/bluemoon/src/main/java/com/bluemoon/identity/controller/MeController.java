package com.bluemoon.identity.controller;

import com.bluemoon.common.security.SecurityUtils;
import com.bluemoon.identity.dto.ChangePasswordRequest;
import com.bluemoon.identity.dto.LoginResponse;
import com.bluemoon.identity.dto.MeResponse;
import com.bluemoon.identity.dto.ProfileUpdateRequest;
import com.bluemoon.identity.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The current account: {@code GET /api/me}, {@code PUT /api/me}, and {@code PUT /api/me/password}. The account is
 * always taken from the token ({@code SecurityUtils.currentUserId()}); requests never carry a user id. {@code GET /api/me}
 * and {@code PUT /api/me/password} stay reachable while {@code mustChangePassword} is set, whereas {@code PUT /api/me}
 * is blocked by {@code MustChangePasswordFilter}. {@code PUT /api/me/password} revokes earlier tokens and returns a
 * fresh {@link LoginResponse}.
 */
@RestController
@RequestMapping(value = "/api/me", produces = MediaType.APPLICATION_JSON_VALUE)
public class MeController {

    private final AccountService accountService;

    public MeController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public MeResponse getMe() {
        return accountService.getMe(SecurityUtils.currentUserId());
    }

    @PutMapping
    @PreAuthorize("isAuthenticated()")
    public MeResponse updateProfile(@Valid @RequestBody ProfileUpdateRequest request) {
        return accountService.updateOwnProfile(SecurityUtils.currentUserId(), request);
    }

    @PutMapping("/password")
    @PreAuthorize("isAuthenticated()")
    public LoginResponse changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        return accountService.changeOwnPassword(SecurityUtils.currentUserId(), request);
    }
}
