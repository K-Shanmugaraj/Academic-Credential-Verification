package com.acvs.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.acvs.entity.InstitutionSigningKey;

/**
 * Repository for managing institution public signing keys.
 */
public interface InstitutionSigningKeyRepository extends JpaRepository<InstitutionSigningKey, Long> {

    Optional<InstitutionSigningKey> findFirstByInstitutionIdAndActiveTrueOrderByCreatedAtDesc(Long institutionId);

    Optional<InstitutionSigningKey> findByKeyId(String keyId);
}
