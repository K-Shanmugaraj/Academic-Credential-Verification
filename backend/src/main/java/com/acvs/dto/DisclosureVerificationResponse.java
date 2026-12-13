package com.acvs.dto;

import java.time.Instant;
import java.util.Map;

/**
 * Cryptographic verification outcome for an approved selective disclosure SD-JWT presentation.
 */
public record DisclosureVerificationResponse(
        Long requestId,
        String requestCode,
        String credentialId,
        boolean cryptographicallyValid,
        boolean signatureValid,
        boolean digestMatchValid,
        boolean issuerTrusted,
        String issuerName,
        String signingKeyId,
        String algorithm,
        Map<String, String> disclosedClaims,
        int undisclosedClaimCount,
        Instant verifiedAt,
        String errorMessage
) {
}
