package com.acvs.dto;

import com.acvs.entity.AccountStatus;
import com.acvs.entity.Role;

/**
 * Response payload for role-protected Phase 2 dashboard verification endpoints.
 */
public record DashboardSummaryResponse(
        Role role,
        String email,
        String fullName,
        AccountStatus status,
        boolean trustedIssuer,
        String message
) {
}
