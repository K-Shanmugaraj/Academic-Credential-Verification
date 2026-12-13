package com.acvs.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Validated request payload for issuing a signed SD-JWT academic credential.
 */
public record IssueCredentialRequest(
        @NotBlank(message = "Student email is required")
        @Email(message = "Student email must be a valid email address")
        String studentEmail,

        @NotBlank(message = "Student name is required")
        @Size(min = 2, max = 120, message = "Student name must be between 2 and 120 characters")
        String studentName,

        @NotBlank(message = "Registration number is required")
        @Size(min = 2, max = 64, message = "Registration number must be between 2 and 64 characters")
        String registrationNumber,

        @Size(max = 180, message = "Institution name must not exceed 180 characters")
        String institutionName,

        @NotBlank(message = "Degree is required")
        @Size(min = 2, max = 120, message = "Degree must be between 2 and 120 characters")
        String degree,

        @NotBlank(message = "Department is required")
        @Size(min = 2, max = 120, message = "Department must be between 2 and 120 characters")
        String department,

        @NotNull(message = "Graduation year is required")
        @Min(value = 1950, message = "Graduation year must be 1950 or later")
        @Max(value = 2100, message = "Graduation year must be 2100 or earlier")
        Integer graduationYear,

        @NotNull(message = "CGPA is required")
        @DecimalMin(value = "0.00", message = "CGPA must be at least 0.00")
        @DecimalMax(value = "10.00", message = "CGPA must not exceed 10.00")
        BigDecimal cgpa,

        @NotNull(message = "Credential issue date is required")
        LocalDate issueDate
) {
}
