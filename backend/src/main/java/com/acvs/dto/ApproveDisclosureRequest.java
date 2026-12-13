package com.acvs.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Optional consent duration specified by a student when approving a disclosure request.
 */
public record ApproveDisclosureRequest(
        @Min(value = 1, message = "Consent duration must be at least 1 hour")
        @Max(value = 720, message = "Consent duration must not exceed 720 hours")
        Integer consentDurationHours
) {
}
