package com.bluemoon.identity.controller;

import com.bluemoon.common.security.SecurityUtils;
import com.bluemoon.identity.dto.ChangePasswordRequest;
import com.bluemoon.identity.dto.MeResponse;
import com.bluemoon.identity.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The current account: {@code GET /api/me} and {@code PUT /api/me/password}. The account is always taken
 * from the token ({@code SecurityUtils.currentUserId()}); requests never carry a user id. Both stay reachable
 * while {@code mustChangePassword} is set.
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

    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("isAuthenticated()")
    public void changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        accountService.changeOwnPassword(SecurityUtils.currentUserId(), request);
    }
}
