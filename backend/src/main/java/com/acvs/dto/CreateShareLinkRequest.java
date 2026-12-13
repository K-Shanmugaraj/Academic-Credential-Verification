package com.acvs.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Request payload for generating an expiring QR/link sharing reference.
 */
public record CreateShareLinkRequest(
        @Min(value = 1, message = "Expiry must be at least 1 hour")
        @Max(value = 720, message = "Expiry must not exceed 720 hours")
        Integer expiryHours
) {
}
