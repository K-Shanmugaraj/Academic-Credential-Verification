package com.acvs.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.acvs.dto.CredentialResponse;
import com.acvs.dto.InstitutionDashboardResponse;
import com.acvs.dto.IssueCredentialRequest;
import com.acvs.dto.RegisteredStudentSummary;
import com.acvs.dto.RevokeCredentialRequest;
import com.acvs.security.CustomUserDetails;
import com.acvs.service.CredentialIssuanceService;

import jakarta.validation.Valid;

/**
 * Endpoints for approved academic institutions to view signing status and issue credentials.
 */
@RestController
@RequestMapping("/api/institution")
@PreAuthorize("hasRole('INSTITUTION')")
public class InstitutionController {

    private final CredentialIssuanceService credentialIssuanceService;

    public InstitutionController(CredentialIssuanceService credentialIssuanceService) {
        this.credentialIssuanceService = credentialIssuanceService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<InstitutionDashboardResponse> getDashboard(
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(credentialIssuanceService.getInstitutionDashboard(principal.getUser()));
    }

    @GetMapping("/students")
    public ResponseEntity<List<RegisteredStudentSummary>> searchStudents(
            @RequestParam(required = false) String search,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(credentialIssuanceService.searchActiveStudents(principal.getUser(), search));
    }

    @GetMapping("/credentials")
    public ResponseEntity<List<CredentialResponse>> listIssuedCredentials(
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(credentialIssuanceService.getInstitutionCredentials(principal.getUser()));
    }

    @PostMapping("/credentials")
    public ResponseEntity<CredentialResponse> issueCredential(
            @Valid @RequestBody IssueCredentialRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(credentialIssuanceService.issueCredential(request, principal.getUser()));
    }

    @PostMapping("/credentials/{credentialId}/revoke")
    public ResponseEntity<CredentialResponse> revokeCredential(
            @PathVariable String credentialId,
            @Valid @RequestBody RevokeCredentialRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(
                credentialIssuanceService.revokeCredential(credentialId, request.reason(), principal.getUser())
        );
    }
}
