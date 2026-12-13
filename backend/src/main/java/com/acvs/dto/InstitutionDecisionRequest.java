package com.acvs.dto;

import jakarta.validation.constraints.Size;

/**
 * Optional decision metadata provided when an admin rejects an institution request.
 */
public record InstitutionDecisionRequest(
        @Size(max = 500, message = "Reason must not exceed 500 characters")
        String reason
) {
}
