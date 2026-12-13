package com.acvs.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import com.acvs.entity.CredentialStatus;

/**
 * Academic credential representation returned to the issuing institution or owning student.
 */
public record CredentialResponse(
        Long id,
        String credentialId,
        String studentName,
        String studentEmail,
        String registrationNumber,
        String institutionName,
        String degree,
        String department,
        Integer graduationYear,
        BigDecimal cgpa,
        LocalDate issueDate,
        String payloadHash,
        String signingKeyId,
        String signatureAlgorithm,
        CredentialStatus status,
        String revocationReason,
        Instant revokedAt,
        String revokedBy,
        boolean cryptographicallyVerified,
        String verificationNote,
        Instant createdAt
) {
}
