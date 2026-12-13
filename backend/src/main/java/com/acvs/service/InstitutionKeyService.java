package com.acvs.service;

import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.UUID;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.acvs.crypto.Ed25519KeyManager;
import com.acvs.dto.SigningKeyResponse;
import com.acvs.entity.AccountStatus;
import com.acvs.entity.InstitutionSigningKey;
import com.acvs.entity.Role;
import com.acvs.entity.User;
import com.acvs.exception.ResourceNotFoundException;
import com.acvs.repository.InstitutionSigningKeyRepository;

/**
 * Manages Ed25519 issuer signing keys with external encrypted private key custody
 * and database-backed public verification keys.
 */
@Service
public class InstitutionKeyService {

    private final InstitutionSigningKeyRepository keyRepository;
    private final Ed25519KeyManager keyManager;
    private final AuditLogService auditLogService;

    public InstitutionKeyService(
            InstitutionSigningKeyRepository keyRepository,
            Ed25519KeyManager keyManager,
            AuditLogService auditLogService
    ) {
        this.keyRepository = keyRepository;
        this.keyManager = keyManager;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public InstitutionSigningKey getOrCreateActiveKey(User institution) {
        assertApprovedInstitution(institution);

        return keyRepository
                .findFirstByInstitutionIdAndActiveTrueOrderByCreatedAtDesc(institution.getId())
                .orElseGet(() -> createNewKeyForInstitution(institution));
    }

    @Transactional(readOnly = true)
    public InstitutionSigningKey findByKeyIdOrThrow(String keyId) {
        return keyRepository.findByKeyId(keyId)
                .orElseThrow(() -> new ResourceNotFoundException("Signing key not found: " + keyId));
    }

    public PrivateKey loadPrivateKey(InstitutionSigningKey signingKey) {
        return keyManager.loadPrivateKey(signingKey.getKeyId());
    }

    public PublicKey parsePublicKey(InstitutionSigningKey signingKey) {
        return keyManager.parsePublicKey(signingKey.getPublicKeyBase64());
    }

    public SigningKeyResponse toResponse(InstitutionSigningKey key) {
        return new SigningKeyResponse(
                key.getKeyId(),
                key.getAlgorithm(),
                key.getPublicKeyBase64(),
                key.isActive(),
                key.getCreatedAt()
        );
    }

    public void assertApprovedInstitution(User user) {
        if (user == null || user.getRole() != Role.INSTITUTION
                || user.getStatus() != AccountStatus.ACTIVE
                || !user.isTrustedIssuer()) {
            throw new AccessDeniedException(
                    "Only active, admin-approved trusted institutions can perform issuer operations"
            );
        }
    }

    private InstitutionSigningKey createNewKeyForInstitution(User institution) {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        String keyId = "inst-" + institution.getId() + "-" + suffix;

        KeyPair keyPair = keyManager.generateAndStoreKeyPair(keyId);
        String publicKeyBase64 = keyManager.encodePublicKey(keyPair.getPublic());

        InstitutionSigningKey signingKey = new InstitutionSigningKey();
        signingKey.setInstitution(institution);
        signingKey.setKeyId(keyId);
        signingKey.setAlgorithm("Ed25519");
        signingKey.setPublicKeyBase64(publicKeyBase64);
        signingKey.setActive(true);

        InstitutionSigningKey saved = keyRepository.save(signingKey);
        auditLogService.recordAction(
                "KEY_GENERATED",
                institution.getEmail(),
                institution,
                "Generated Ed25519 issuer keypair (" + keyId + ") with external AES-256-GCM custody"
        );
        return saved;
    }
}
