package com.acvs.dto;

import java.util.List;

/**
 * Institution dashboard payload containing profile, signing key status, and credential metrics.
 */
public record InstitutionDashboardResponse(
        UserResponse institution,
        SigningKeyResponse signingKey,
        long totalIssuedCredentials,
        long activeCredentials,
        long revokedCredentials,
        List<CredentialResponse> recentCredentials
) {
}
