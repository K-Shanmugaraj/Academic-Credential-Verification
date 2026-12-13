package com.acvs.dto;

import java.time.Instant;

/**
 * Student-facing summary of a generated QR/link sharing reference.
 */
public record ShareLinkResponse(
        Long id,
        String shareToken,
        String credentialId,
        String degree,
        String institutionName,
        Instant expiresAt,
        boolean revoked,
        Instant revokedAt,
        int accessCount,
        boolean active,
        Instant createdAt
) {
}
