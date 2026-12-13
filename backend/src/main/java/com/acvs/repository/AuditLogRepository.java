package com.acvs.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.acvs.entity.AuditLog;

/**
 * Repository for querying administrative audit log records.
 */
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    List<AuditLog> findTop15ByOrderByCreatedAtDesc();

    @Query("""
            SELECT a FROM AuditLog a
            WHERE (:action IS NULL OR :action = '' OR a.action = :action)
              AND (:search IS NULL OR :search = '' OR
                   LOWER(a.actorEmail) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(COALESCE(a.targetEmail, '')) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(a.details) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY a.createdAt DESC
            """)
    List<AuditLog> searchLogs(
            @Param("action") String action,
            @Param("search") String search
    );
}
