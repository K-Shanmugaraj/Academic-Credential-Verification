package com.acvs.service;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.acvs.dto.AdminDashboardResponse;
import com.acvs.dto.AuditLogResponse;
import com.acvs.dto.UserResponse;
import com.acvs.entity.AccountStatus;
import com.acvs.entity.Role;
import com.acvs.entity.User;
import com.acvs.exception.ResourceNotFoundException;
import com.acvs.repository.UserRepository;

/**
 * Provides administrative dashboard statistics, institution approval workflows,
 * user status moderation, and audit log retrieval.
 */
@Service
public class AdminService {

    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    public AdminService(UserRepository userRepository, AuditLogService auditLogService) {
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public AdminDashboardResponse getDashboardSummary() {
        return new AdminDashboardResponse(
                userRepository.countByRole(Role.STUDENT),
                userRepository.countByRole(Role.VERIFIER),
                userRepository.countByRole(Role.INSTITUTION),
                userRepository.countByRoleAndStatus(Role.INSTITUTION, AccountStatus.PENDING_APPROVAL),
                userRepository.countByRoleAndStatusAndTrustedIssuer(Role.INSTITUTION, AccountStatus.ACTIVE, true),
                userRepository.countByRoleAndStatus(Role.INSTITUTION, AccountStatus.REJECTED),
                userRepository.countByStatus(AccountStatus.SUSPENDED),
                auditLogService.getRecentActivities()
        );
    }

    @Transactional(readOnly = true)
    public List<UserResponse> getInstitutions(AccountStatus status, String search) {
        return userRepository.searchUsers(Role.INSTITUTION, status, trimToNull(search))
                .stream()
                .map(UserResponse::from)
                .toList();
    }

    @Transactional
    public UserResponse approveInstitution(Long institutionId, String adminEmail) {
        User institution = findInstitutionOrThrow(institutionId);
        if (institution.getStatus() == AccountStatus.ACTIVE && institution.isTrustedIssuer()) {
            throw new IllegalStateException("Institution is already approved");
        }

        institution.setStatus(AccountStatus.ACTIVE);
        institution.setTrustedIssuer(true);
        institution.setReviewedAt(Instant.now());
        institution.setReviewedBy(adminEmail);
        institution.setRejectionReason(null);

        User saved = userRepository.save(institution);
        auditLogService.recordAction(
                "INSTITUTION_APPROVED",
                adminEmail,
                saved,
                "Approved institution '" + displayOrg(saved) + "' as a trusted issuer"
        );
        return UserResponse.from(saved);
    }

    @Transactional
    public UserResponse rejectInstitution(Long institutionId, String reason, String adminEmail) {
        User institution = findInstitutionOrThrow(institutionId);
        if (institution.getStatus() == AccountStatus.REJECTED) {
            throw new IllegalStateException("Institution request is already rejected");
        }

        String normalizedReason = trimToNull(reason);
        if (normalizedReason == null) {
            normalizedReason = "Rejected by administrator";
        }

        institution.setStatus(AccountStatus.REJECTED);
        institution.setTrustedIssuer(false);
        institution.setReviewedAt(Instant.now());
        institution.setReviewedBy(adminEmail);
        institution.setRejectionReason(normalizedReason);

        User saved = userRepository.save(institution);
        auditLogService.recordAction(
                "INSTITUTION_REJECTED",
                adminEmail,
                saved,
                "Rejected institution '" + displayOrg(saved) + "': " + normalizedReason
        );
        return UserResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> getUsers(Role role, AccountStatus status, String search) {
        return userRepository.searchUsers(role, status, trimToNull(search))
                .stream()
                .map(UserResponse::from)
                .toList();
    }

    @Transactional
    public UserResponse updateUserStatus(Long userId, AccountStatus nextStatus, String adminEmail) {
        if (nextStatus != AccountStatus.ACTIVE && nextStatus != AccountStatus.SUSPENDED) {
            throw new IllegalStateException("Administrators may only set status to ACTIVE or SUSPENDED");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        if (user.getEmail().equalsIgnoreCase(adminEmail) && nextStatus == AccountStatus.SUSPENDED) {
            throw new IllegalStateException("Administrators cannot deactivate their own account");
        }

        if (user.getRole() == Role.INSTITUTION && !user.isTrustedIssuer()) {
            throw new IllegalStateException(
                    "Unapproved institution requests must be handled via institution approval or rejection"
            );
        }

        if (user.getStatus() == nextStatus) {
            throw new IllegalStateException("User account is already " + nextStatus.name());
        }

        user.setStatus(nextStatus);
        User saved = userRepository.save(user);

        String action = nextStatus == AccountStatus.ACTIVE ? "USER_ACTIVATED" : "USER_DEACTIVATED";
        String verb = nextStatus == AccountStatus.ACTIVE ? "Activated" : "Deactivated";
        auditLogService.recordAction(
                action,
                adminEmail,
                saved,
                verb + " " + saved.getRole().name() + " account (" + saved.getEmail() + ")"
        );
        return UserResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> getAuditLogs(String action, String search) {
        return auditLogService.searchLogs(action, search);
    }

    private User findInstitutionOrThrow(Long institutionId) {
        User user = userRepository.findById(institutionId)
                .orElseThrow(() -> new ResourceNotFoundException("Institution account not found"));
        if (user.getRole() != Role.INSTITUTION) {
            throw new IllegalStateException("Target account is not an INSTITUTION");
        }
        return user;
    }

    private String displayOrg(User user) {
        return user.getOrganizationName() != null && !user.getOrganizationName().isBlank()
                ? user.getOrganizationName()
                : user.getEmail();
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
