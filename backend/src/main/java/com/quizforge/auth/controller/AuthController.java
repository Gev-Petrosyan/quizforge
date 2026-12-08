package com.quizforge.auth.controller;

import com.quizforge.auth.dto.AuthDtos.AuthResponse;
import com.quizforge.auth.dto.AuthDtos.LoginRequest;
import com.quizforge.auth.dto.AuthDtos.RegisterRequest;
import com.quizforge.auth.service.AuthService;
import com.quizforge.auth.web.BearerTokens;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an account and sign in",
            description = "Usernames are case-insensitive. Returns a bearer token for the new session.")
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    @Operation(summary = "Sign in", description = "Returns a new bearer token; other sessions stay valid.")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Sign out", description = """
            Revokes the bearer token sent with this request. Idempotent: a missing, unknown or expired token \
            also returns 204, so a client can always clear its local session.""")
    public void logout(@RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        BearerTokens.extract(authorization).ifPresent(authService::logout);
    }
}
