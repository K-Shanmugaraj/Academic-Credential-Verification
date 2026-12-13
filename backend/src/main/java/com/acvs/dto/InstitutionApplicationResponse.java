package com.acvs.dto;

/**
 * Response returned when an institution submits a pending onboarding application.
 */
public record InstitutionApplicationResponse(
        String message,
        UserResponse user
) {
}
