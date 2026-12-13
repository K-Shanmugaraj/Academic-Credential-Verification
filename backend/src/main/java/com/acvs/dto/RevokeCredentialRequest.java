package com.acvs.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Validated request payload for revoking an issued academic credential.
 */
public record RevokeCredentialRequest(
        @NotBlank(message = "Revocation reason is required")
        @Size(min = 5, max = 500, message = "Revocation reason must be between 5 and 500 characters")
        String reason
) {
}
