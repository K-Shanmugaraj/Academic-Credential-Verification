package com.acvs.dto;

import java.time.Instant;

import com.acvs.entity.AccountStatus;
import com.acvs.entity.Role;
import com.acvs.entity.User;

/**
 * Sanitized user profile returned in API responses without password hashes.
 */
public record UserResponse(
        Long id,
        String fullName,
        String email,
        Role role,
        AccountStatus status,
        String organizationName,
        boolean trustedIssuer,
        Instant reviewedAt,
        String reviewedBy,
        String rejectionReason,
        Instant createdAt,
        Instant updatedAt
) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.getStatus(),
                user.getOrganizationName(),
                user.isTrustedIssuer(),
                user.getReviewedAt(),
                user.getReviewedBy(),
                user.getRejectionReason(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
