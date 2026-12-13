package com.acvs.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.acvs.dto.AuthResponse;
import com.acvs.dto.InstitutionApplicationRequest;
import com.acvs.dto.InstitutionApplicationResponse;
import com.acvs.dto.LoginRequest;
import com.acvs.dto.RegisterRequest;
import com.acvs.dto.UserResponse;
import com.acvs.security.CustomUserDetails;
import com.acvs.service.AuthService;

import jakarta.validation.Valid;

/**
 * Exposes registration, login, and authenticated profile endpoints.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/institution-requests")
    public ResponseEntity<InstitutionApplicationResponse> submitInstitutionRequest(
            @Valid @RequestBody InstitutionApplicationRequest request
    ) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(authService.submitInstitutionApplication(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> getCurrentUser(@AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(authService.getCurrentUser(principal));
    }
}
