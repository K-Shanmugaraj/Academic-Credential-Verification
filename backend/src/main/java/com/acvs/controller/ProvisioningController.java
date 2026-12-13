package com.acvs.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.acvs.dto.AdminProvisionRequest;
import com.acvs.dto.UserResponse;
import com.acvs.service.ProvisioningService;

import jakarta.validation.Valid;

/**
 * Controlled provisioning endpoints for activating verified institutions and provisioning admins.
 */
@RestController
@RequestMapping("/api/provisioning")
public class ProvisioningController {

    private final ProvisioningService provisioningService;

    public ProvisioningController(ProvisioningService provisioningService) {
        this.provisioningService = provisioningService;
    }

    @PostMapping("/institutions/{userId}/approve")
    public ResponseEntity<UserResponse> approveInstitution(
            @PathVariable Long userId,
            @RequestHeader(value = "X-Provisioning-Secret", required = false) String provisioningSecret
    ) {
        return ResponseEntity.ok(provisioningService.approveInstitution(userId, provisioningSecret));
    }

    @PostMapping("/admins")
    public ResponseEntity<UserResponse> provisionAdmin(
            @Valid @RequestBody AdminProvisionRequest request,
            @RequestHeader(value = "X-Provisioning-Secret", required = false) String provisioningSecret
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(provisioningService.provisionAdmin(request, provisioningSecret));
    }
}
