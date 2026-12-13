package com.acvs.dto;

import java.time.Instant;

import com.acvs.entity.AuditLog;
import com.acvs.entity.Role;

/**
 * Sanitized audit log entry returned to administrators.
 */
public record AuditLogResponse(
        Long id,
        String action,
        String actorEmail,
        Long targetUserId,
        String targetEmail,
        Role targetRole,
        String details,
        Instant createdAt
) {
    public static AuditLogResponse from(AuditLog log) {
        return new AuditLogResponse(
                log.getId(),
                log.getAction(),
                log.getActorEmail(),
                log.getTargetUserId(),
                log.getTargetEmail(),
                log.getTargetRole(),
                log.getDetails(),
                log.getCreatedAt()
        );
    }
}
