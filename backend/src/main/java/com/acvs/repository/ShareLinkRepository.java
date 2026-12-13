package com.acvs.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.acvs.entity.ShareLink;

/**
 * Repository for managing revocable QR/link credential sharing references.
 */
public interface ShareLinkRepository extends JpaRepository<ShareLink, Long> {

    Optional<ShareLink> findByShareToken(String shareToken);

    @Query("SELECT s FROM ShareLink s JOIN FETCH s.credential WHERE s.student.id = :studentId ORDER BY s.createdAt DESC")
    List<ShareLink> findByStudentIdOrderByCreatedAtDesc(@Param("studentId") Long studentId);

    boolean existsByShareToken(String shareToken);
}
