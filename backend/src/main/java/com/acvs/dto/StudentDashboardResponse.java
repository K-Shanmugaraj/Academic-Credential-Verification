package com.acvs.dto;

import java.util.List;

/**
 * Student dashboard payload containing profile, issued credentials, and verification counts.
 */
public record StudentDashboardResponse(
        UserResponse student,
        long totalCredentials,
        long verifiedCredentials,
        List<CredentialResponse> credentials
) {
}
