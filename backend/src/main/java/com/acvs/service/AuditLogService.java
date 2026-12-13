package com.acvs.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.acvs.dto.AuditLogResponse;
import com.acvs.entity.AuditLog;
import com.acvs.entity.User;
import com.acvs.repository.AuditLogRepository;

/**
 * Records and queries immutable administrative audit trail events.
 */
@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void recordAction(String action, String actorEmail, User targetUser, String details) {
        AuditLog log = new AuditLog();
        log.setAction(action);
        log.setActorEmail(actorEmail);
        if (targetUser != null) {
            log.setTargetUserId(targetUser.getId());
            log.setTargetEmail(targetUser.getEmail());
            log.setTargetRole(targetUser.getRole());
        }
        log.setDetails(details);
        auditLogRepository.save(log);
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> getRecentActivities() {
        return auditLogRepository.findTop15ByOrderByCreatedAtDesc()
                .stream()
                .map(AuditLogResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> searchLogs(String action, String search) {
        String normalizedAction = action == null ? null : action.trim();
        String normalizedSearch = search == null ? null : search.trim();
        return auditLogRepository.searchLogs(normalizedAction, normalizedSearch)
                .stream()
                .map(AuditLogResponse::from)
                .toList();
    }
}
