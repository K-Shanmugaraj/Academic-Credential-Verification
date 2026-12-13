package com.acvs.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for institution onboarding applications requiring approval.
 */
public record InstitutionApplicationRequest(
        @NotBlank(message = "Contact full name is required")
        @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters")
        String fullName,

        @NotBlank(message = "Institutional email is required")
        @Email(message = "Email must be a valid email address")
        @Size(max = 180, message = "Email must not exceed 180 characters")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
        String password,

        @NotBlank(message = "Institution name is required")
        @Size(min = 2, max = 180, message = "Institution name must be between 2 and 180 characters")
        String organizationName
) {
}
