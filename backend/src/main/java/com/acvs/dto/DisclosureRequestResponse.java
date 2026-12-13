package com.acvs.dto;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

import com.acvs.entity.CredentialClaim;
import com.acvs.entity.DisclosureRequestStatus;

/**
 * Sanitized selective disclosure request view.
 * Disclosed claims remain empty unless the student has approved and consent is unexpired.
 */
public record DisclosureRequestResponse(
        Long id,
        String requestCode,
        String credentialId,
        DisclosureRequestStatus status,
        Set<CredentialClaim> requestedClaims,
        String purpose,
        String verifierName,
        String verifierEmail,
        String verifierOrganization,
        Instant expiresAt,
        Instant consentExpiresAt,
        Instant respondedAt,
        String rejectionReason,
        Instant verifiedAt,
        Instant createdAt,
        boolean hasPresentation,
        Map<String, String> disclosedClaims
) {
}
