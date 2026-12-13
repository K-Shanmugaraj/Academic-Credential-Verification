package com.acvs.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.acvs.dto.CreateDisclosureRequest;
import com.acvs.dto.CreateShareDisclosureRequest;
import com.acvs.dto.DisclosureRequestResponse;
import com.acvs.dto.DisclosureVerificationResponse;
import com.acvs.dto.ShareLinkResolutionResponse;
import com.acvs.dto.VerifierDashboardResponse;
import com.acvs.security.CustomUserDetails;
import com.acvs.service.DisclosureService;
import com.acvs.service.ShareService;

import jakarta.validation.Valid;

/**
 * Endpoints for verifiers to request selective disclosures and cryptographically verify presentations.
 */
@RestController
@RequestMapping("/api/verifier")
@PreAuthorize("hasRole('VERIFIER')")
public class VerifierController {

    private final DisclosureService disclosureService;
    private final ShareService shareService;

    public VerifierController(DisclosureService disclosureService, ShareService shareService) {
        this.disclosureService = disclosureService;
        this.shareService = shareService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<VerifierDashboardResponse> getDashboard(
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(disclosureService.getVerifierDashboard(principal.getUser()));
    }

    @PostMapping("/disclosure-requests")
    public ResponseEntity<DisclosureRequestResponse> createDisclosureRequest(
            @Valid @RequestBody CreateDisclosureRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(disclosureService.createRequest(request, principal.getUser()));
    }

    @GetMapping("/disclosure-requests/{id}")
    public ResponseEntity<DisclosureRequestResponse> getDisclosureRequest(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(disclosureService.getVerifierRequest(id, principal.getUser()));
    }

    @PostMapping("/disclosure-requests/{id}/verify")
    public ResponseEntity<DisclosureVerificationResponse> verifyDisclosureRequest(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(disclosureService.verifyPresentation(id, principal.getUser()));
    }

    @GetMapping("/share-links/{token}")
    public ResponseEntity<ShareLinkResolutionResponse> resolveShareLink(
            @PathVariable String token,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(shareService.resolveForVerifier(token, principal.getUser()));
    }

    @PostMapping("/share-links/{token}/disclosure-requests")
    public ResponseEntity<DisclosureRequestResponse> createDisclosureFromShareLink(
            @PathVariable String token,
            @Valid @RequestBody CreateShareDisclosureRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(shareService.createDisclosureFromShareToken(token, request, principal.getUser()));
    }
}
