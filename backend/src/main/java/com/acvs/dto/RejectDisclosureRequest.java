package com.acvs.dto;

import jakarta.validation.constraints.Size;

/**
 * Optional rejection reason provided by a student when declining a disclosure request.
 */
public record RejectDisclosureRequest(
        @Size(max = 500, message = "Reason must not exceed 500 characters")
        String reason
) {
}
