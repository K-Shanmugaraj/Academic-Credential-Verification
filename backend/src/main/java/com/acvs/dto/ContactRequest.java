package com.acvs.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for public contact form submissions.
 */
public record ContactRequest(
        @NotBlank(message = "Name is required.")
        @Size(min = 2, max = 100, message = "Name must be between 2 and 100 characters.")
        String name,

        @NotBlank(message = "Email is required.")
        @Email(message = "Please provide a valid email address.")
        @Size(max = 150, message = "Email must not exceed 150 characters.")
        String email,

        @NotBlank(message = "Subject is required.")
        @Size(min = 3, max = 150, message = "Subject must be between 3 and 150 characters.")
        String subject,

        @NotBlank(message = "Message is required.")
        @Size(min = 10, max = 3000, message = "Message must be between 10 and 3000 characters.")
        String message,

        /**
         * Optional honeypot field for basic anti-spam filtering. Must remain empty for legitimate users.
         */
        @Size(max = 200)
        String website
) {
}
