package com.acvs.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.acvs.dto.AdminDashboardResponse;
import com.acvs.dto.AuditLogResponse;
import com.acvs.dto.InstitutionDecisionRequest;
import com.acvs.dto.UserResponse;
import com.acvs.dto.UserStatusUpdateRequest;
import com.acvs.entity.AccountStatus;
import com.acvs.entity.Role;
import com.acvs.security.CustomUserDetails;
import com.acvs.service.AdminService;

import jakarta.validation.Valid;

/**
 * Administrative REST endpoints strictly restricted to ROLE_ADMIN.
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<AdminDashboardResponse> getDashboard() {
        return ResponseEntity.ok(adminService.getDashboardSummary());
    }

    @GetMapping("/institutions")
    public ResponseEntity<List<UserResponse>> listInstitutions(
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(required = false) String search
    ) {
        return ResponseEntity.ok(adminService.getInstitutions(status, search));
    }

    @PostMapping("/institutions/{id}/approve")
    public ResponseEntity<UserResponse> approveInstitution(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(adminService.approveInstitution(id, principal.getUsername()));
    }

    @PostMapping("/institutions/{id}/reject")
    public ResponseEntity<UserResponse> rejectInstitution(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) InstitutionDecisionRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        String reason = request != null ? request.reason() : null;
        return ResponseEntity.ok(adminService.rejectInstitution(id, reason, principal.getUsername()));
    }

    @GetMapping("/users")
    public ResponseEntity<List<UserResponse>> listUsers(
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(required = false) String search
    ) {
        return ResponseEntity.ok(adminService.getUsers(role, status, search));
    }

    @PatchMapping("/users/{id}/status")
    public ResponseEntity<UserResponse> updateUserStatus(
            @PathVariable Long id,
            @Valid @RequestBody UserStatusUpdateRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(
                adminService.updateUserStatus(id, request.status(), principal.getUsername())
        );
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<List<AuditLogResponse>> listAuditLogs(
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String search
    ) {
        return ResponseEntity.ok(adminService.getAuditLogs(action, search));
    }
}
