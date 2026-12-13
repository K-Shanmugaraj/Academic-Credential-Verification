package com.acvs.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.acvs.dto.AdminProvisionRequest;
import com.acvs.dto.UserResponse;
import com.acvs.entity.AccountStatus;
import com.acvs.entity.Role;
import com.acvs.entity.User;
import com.acvs.exception.DuplicateEmailException;
import com.acvs.exception.InvalidProvisioningSecretException;
import com.acvs.exception.ResourceNotFoundException;
import com.acvs.repository.UserRepository;

/**
 * Provides controlled provisioning for INSTITUTION approvals and initial ADMIN accounts
 * authenticated via X-Provisioning-Secret.
 */
@Service
public class ProvisioningService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;
    private final String provisioningSecret;

    public ProvisioningService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuditLogService auditLogService,
            @Value("${app.provisioning.secret:}") String provisioningSecret
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditLogService = auditLogService;
        this.provisioningSecret = provisioningSecret;
    }

    @Transactional
    public UserResponse approveInstitution(Long userId, String providedSecret) {
        verifySecret(providedSecret);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        if (user.getRole() != Role.INSTITUTION) {
            throw new IllegalStateException("Only INSTITUTION accounts can be approved as trusted issuers");
        }

        user.setStatus(AccountStatus.ACTIVE);
        user.setTrustedIssuer(true);
        user.setReviewedAt(Instant.now());
        user.setReviewedBy("SYSTEM_PROVISIONING");
        user.setRejectionReason(null);

        User saved = userRepository.save(user);
        auditLogService.recordAction(
                "INSTITUTION_APPROVED",
                "SYSTEM_PROVISIONING",
                saved,
                "Approved institution via controlled provisioning: " + saved.getOrganizationName()
        );
        return UserResponse.from(saved);
    }

    @Transactional
    public UserResponse provisionAdmin(AdminProvisionRequest request, String providedSecret) {
        verifySecret(providedSecret);

        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateEmailException("An account with this email is already registered");
        }

        User admin = new User();
        admin.setFullName(request.fullName().trim());
        admin.setEmail(normalizedEmail);
        admin.setPasswordHash(passwordEncoder.encode(request.password()));
        admin.setRole(Role.ADMIN);
        admin.setStatus(AccountStatus.ACTIVE);
        admin.setTrustedIssuer(false);

        User saved = userRepository.save(admin);
        auditLogService.recordAction(
                "ADMIN_PROVISIONED",
                "SYSTEM_PROVISIONING",
                saved,
                "Provisioned administrator account via controlled provisioning"
        );
        return UserResponse.from(saved);
    }

    private void verifySecret(String providedSecret) {
        if (provisioningSecret == null || provisioningSecret.isBlank()) {
            throw new InvalidProvisioningSecretException(
                    "Controlled provisioning is disabled because PROVISIONING_SECRET is not configured"
            );
        }

        if (providedSecret == null || !MessageDigest.isEqual(
                provisioningSecret.getBytes(StandardCharsets.UTF_8),
                providedSecret.getBytes(StandardCharsets.UTF_8)
        )) {
            throw new InvalidProvisioningSecretException("Invalid provisioning secret");
        }
    }
}
