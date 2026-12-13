package com.acvs.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.acvs.dto.ApproveDisclosureRequest;
import com.acvs.dto.CreateShareLinkRequest;
import com.acvs.dto.CredentialResponse;
import com.acvs.dto.DisclosureRequestResponse;
import com.acvs.dto.RejectDisclosureRequest;
import com.acvs.dto.ShareLinkResponse;
import com.acvs.dto.StudentDashboardResponse;
import com.acvs.security.CustomUserDetails;
import com.acvs.service.CredentialIssuanceService;
import com.acvs.service.DisclosureService;
import com.acvs.service.ShareService;

import jakarta.validation.Valid;

/**
 * Endpoints for authenticated students to view credentials and manage selective disclosure consent.
 */
@RestController
@RequestMapping("/api/student")
@PreAuthorize("hasRole('STUDENT')")
public class StudentController {

    private final CredentialIssuanceService credentialIssuanceService;
    private final DisclosureService disclosureService;
    private final ShareService shareService;

    public StudentController(
            CredentialIssuanceService credentialIssuanceService,
            DisclosureService disclosureService,
            ShareService shareService
    ) {
        this.credentialIssuanceService = credentialIssuanceService;
        this.disclosureService = disclosureService;
        this.shareService = shareService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<StudentDashboardResponse> getDashboard(
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(credentialIssuanceService.getStudentDashboard(principal.getUser()));
    }

    @GetMapping("/credentials")
    public ResponseEntity<List<CredentialResponse>> listMyCredentials(
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(credentialIssuanceService.getStudentCredentials(principal.getUser()));
    }

    @GetMapping("/credentials/{credentialId}")
    public ResponseEntity<CredentialResponse> getMyCredential(
            @PathVariable String credentialId,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(
                credentialIssuanceService.getStudentCredentialByCredentialId(credentialId, principal.getUser())
        );
    }

    @GetMapping("/disclosure-requests")
    public ResponseEntity<List<DisclosureRequestResponse>> listDisclosureRequests(
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(disclosureService.getStudentRequests(principal.getUser()));
    }

    @PostMapping("/disclosure-requests/{id}/approve")
    public ResponseEntity<DisclosureRequestResponse> approveDisclosureRequest(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) ApproveDisclosureRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        Integer durationHours = request != null ? request.consentDurationHours() : null;
        return ResponseEntity.ok(disclosureService.approveRequest(id, durationHours, principal.getUser()));
    }

    @PostMapping("/disclosure-requests/{id}/reject")
    public ResponseEntity<DisclosureRequestResponse> rejectDisclosureRequest(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) RejectDisclosureRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        String reason = request != null ? request.reason() : null;
        return ResponseEntity.ok(disclosureService.rejectRequest(id, reason, principal.getUser()));
    }

    @PostMapping("/credentials/{credentialId}/share-links")
    public ResponseEntity<ShareLinkResponse> createShareLink(
            @PathVariable String credentialId,
            @Valid @RequestBody(required = false) CreateShareLinkRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        Integer expiryHours = request != null ? request.expiryHours() : null;
        return ResponseEntity.ok(shareService.createShareLink(credentialId, expiryHours, principal.getUser()));
    }

    @GetMapping("/share-links")
    public ResponseEntity<List<ShareLinkResponse>> listShareLinks(
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(shareService.getStudentShareLinks(principal.getUser()));
    }

    @PostMapping("/share-links/{id}/revoke")
    public ResponseEntity<ShareLinkResponse> revokeShareLink(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(shareService.revokeShareLink(id, principal.getUser()));
    }
}
