package com.bluemoon.identity.controller;

import com.bluemoon.identity.dto.LoginRequest;
import com.bluemoon.identity.dto.LoginResponse;
import com.bluemoon.identity.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code POST /api/auth/login}: the only endpoint without {@code @PreAuthorize}.
 * {@code JwtAuthenticationFilter} skips this path, so a stale token sent by the frontend does not block login.
 */
@RestController
@RequestMapping(value = "/api/auth", produces = MediaType.APPLICATION_JSON_VALUE)
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }
}
