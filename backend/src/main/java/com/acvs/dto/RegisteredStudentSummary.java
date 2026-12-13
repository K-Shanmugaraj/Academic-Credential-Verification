package com.acvs.dto;

/**
 * Minimal active student summary for institution credential issuance selection.
 */
public record RegisteredStudentSummary(
        Long id,
        String fullName,
        String email
) {
}
