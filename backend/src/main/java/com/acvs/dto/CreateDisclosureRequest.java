package com.acvs.dto;

import java.util.Set;

import com.acvs.entity.CredentialClaim;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

/**
 * Request payload for a verifier requesting selective academic credential claims.
 */
public record CreateDisclosureRequest(
        @NotBlank(message = "Credential ID is required")
        String credentialId,

        @NotEmpty(message = "At least one claim must be requested")
        Set<CredentialClaim> requestedClaims,

        @NotBlank(message = "Verification purpose is required")
        @Size(min = 3, max = 300, message = "Purpose must be between 3 and 300 characters")
        String purpose,

        @Min(value = 1, message = "Expiry must be at least 1 hour")
        @Max(value = 720, message = "Expiry must not exceed 720 hours")
        Integer expiryHours
) {
}
