package com.acvs.dto;

import java.time.Instant;

import com.acvs.entity.CredentialStatus;

/**
 * Non-sensitive credential reference returned to a verifier resolving a QR/share link.
 * Never exposes private keys or undisclosed student claims.
 */
public record ShareLinkResolutionResponse(
        String shareToken,
        String credentialId,
        String institutionName,
        CredentialStatus credentialStatus,
        Instant expiresAt,
        boolean active,
        String message
) {
}
