package com.acvs.dto;

import java.time.Instant;

/**
 * Public Ed25519 verification key metadata exposed to authorized institution views.
 */
public record SigningKeyResponse(
        String keyId,
        String algorithm,
        String publicKeyBase64,
        boolean active,
        Instant createdAt
) {
}
