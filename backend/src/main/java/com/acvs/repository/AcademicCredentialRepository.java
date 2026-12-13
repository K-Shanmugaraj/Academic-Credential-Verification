package com.acvs.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.acvs.entity.AcademicCredential;
import com.acvs.entity.CredentialStatus;

/**
 * Repository for managing issued academic credentials.
 */
public interface AcademicCredentialRepository extends JpaRepository<AcademicCredential, Long> {

    List<AcademicCredential> findByInstitutionIdOrderByCreatedAtDesc(Long institutionId);

    List<AcademicCredential> findByStudentIdOrderByCreatedAtDesc(Long studentId);

    Optional<AcademicCredential> findByCredentialId(String credentialId);

    Optional<AcademicCredential> findByCredentialIdAndStudentId(String credentialId, Long studentId);

    long countByInstitutionId(Long institutionId);

    long countByInstitutionIdAndStatus(Long institutionId, CredentialStatus status);

    long countByStudentId(Long studentId);

    boolean existsByCredentialId(String credentialId);
}
