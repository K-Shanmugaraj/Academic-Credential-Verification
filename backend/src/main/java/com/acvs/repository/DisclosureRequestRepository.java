package com.acvs.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.acvs.entity.DisclosureRequest;
import com.acvs.entity.DisclosureRequestStatus;

/**
 * Repository for managing verifier disclosure requests and student consent records.
 */
public interface DisclosureRequestRepository extends JpaRepository<DisclosureRequest, Long> {

    List<DisclosureRequest> findByVerifierIdOrderByCreatedAtDesc(Long verifierId);

    List<DisclosureRequest> findByStudentIdOrderByCreatedAtDesc(Long studentId);

    long countByVerifierId(Long verifierId);

    long countByVerifierIdAndStatus(Long verifierId, DisclosureRequestStatus status);

    boolean existsByRequestCode(String requestCode);
}
