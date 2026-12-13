package com.acvs.dto;

import java.util.List;

/**
 * Real-time summary metrics and recent administrative activities for the Admin Dashboard.
 */
public record AdminDashboardResponse(
        long totalStudents,
        long totalVerifiers,
        long totalInstitutions,
        long pendingInstitutions,
        long approvedInstitutions,
        long rejectedInstitutions,
        long suspendedUsers,
        List<AuditLogResponse> recentActivities
) {
}
