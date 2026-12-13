package com.acvs.service;

import java.security.PublicKey;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.Year;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.acvs.crypto.AesGcmEncryptionService;
import com.acvs.crypto.SdJwtService;
import com.acvs.dto.CreateDisclosureRequest;
import com.acvs.dto.DisclosureRequestResponse;
import com.acvs.dto.DisclosureVerificationResponse;
import com.acvs.dto.UserResponse;
import com.acvs.dto.VerifierDashboardResponse;
import com.acvs.entity.AcademicCredential;
import com.acvs.entity.AccountStatus;
import com.acvs.entity.CredentialClaim;
import com.acvs.entity.CredentialStatus;
import com.acvs.entity.DisclosureRequest;
import com.acvs.entity.DisclosureRequestStatus;
import com.acvs.entity.InstitutionSigningKey;
import com.acvs.entity.Role;
import com.acvs.entity.User;
import com.acvs.exception.ResourceNotFoundException;
import com.acvs.repository.AcademicCredentialRepository;
import com.acvs.repository.DisclosureRequestRepository;

/**
 * Manages privacy-preserving selective disclosure requests, student consent enforcement,
 * expiry tracking, and cryptographic SD-JWT verification.
 */
@Service
public class DisclosureService {

    private final DisclosureRequestRepository disclosureRepository;
    private final AcademicCredentialRepository credentialRepository;
    private final CredentialIssuanceService credentialIssuanceService;
    private final InstitutionKeyService institutionKeyService;
    private final SdJwtService sdJwtService;
    private final AesGcmEncryptionService encryptionService;
    private final AuditLogService auditLogService;
    private final SecureRandom secureRandom = new SecureRandom();

    public DisclosureService(
            DisclosureRequestRepository disclosureRepository,
            AcademicCredentialRepository credentialRepository,
            CredentialIssuanceService credentialIssuanceService,
            InstitutionKeyService institutionKeyService,
            SdJwtService sdJwtService,
            AesGcmEncryptionService encryptionService,
            AuditLogService auditLogService
    ) {
        this.disclosureRepository = disclosureRepository;
        this.credentialRepository = credentialRepository;
        this.credentialIssuanceService = credentialIssuanceService;
        this.institutionKeyService = institutionKeyService;
        this.sdJwtService = sdJwtService;
        this.encryptionService = encryptionService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public DisclosureRequestResponse createRequest(CreateDisclosureRequest request, User verifier) {
        if (verifier.getRole() != Role.VERIFIER || verifier.getStatus() != AccountStatus.ACTIVE) {
            throw new AccessDeniedException("Only active VERIFIER accounts can request credential disclosures");
        }

        AcademicCredential credential = credentialRepository
                .findByCredentialId(request.credentialId().trim())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Academic credential not found: " + request.credentialId().trim()
                ));

        if (credential.getStatus() != CredentialStatus.ISSUED) {
            throw new IllegalStateException("Cannot request disclosure for a revoked credential");
        }

        int expiryHours = request.expiryHours() != null ? request.expiryHours() : 24;
        DisclosureRequest entity = new DisclosureRequest();
        entity.setRequestCode(generateUniqueRequestCode());
        entity.setVerifier(verifier);
        entity.setStudent(credential.getStudent());
        entity.setCredential(credential);
        entity.setRequestedClaims(request.requestedClaims());
        entity.setPurpose(request.purpose().trim());
        entity.setStatus(DisclosureRequestStatus.PENDING);
        entity.setExpiresAt(Instant.now().plus(expiryHours, ChronoUnit.HOURS));

        DisclosureRequest saved = disclosureRepository.save(entity);
        auditLogService.recordAction(
                "DISCLOSURE_REQUESTED",
                verifier.getEmail(),
                credential.getStudent(),
                "Requested " + saved.getRequestedClaims().size() + " claims for credential "
                        + credential.getCredentialId() + " (" + saved.getRequestCode() + ")"
        );
        return toResponse(saved);
    }

    @Transactional
    public VerifierDashboardResponse getVerifierDashboard(User verifier) {
        List<DisclosureRequest> all = disclosureRepository.findByVerifierIdOrderByCreatedAtDesc(verifier.getId());
        all.forEach(this::refreshExpiryIfNeeded);

        List<DisclosureRequestResponse> responses = all.stream().map(this::toResponse).toList();
        long pending = all.stream().filter(r -> r.getStatus() == DisclosureRequestStatus.PENDING).count();
        long approved = all.stream().filter(r -> r.getStatus() == DisclosureRequestStatus.APPROVED).count();
        long rejected = all.stream().filter(r -> r.getStatus() == DisclosureRequestStatus.REJECTED).count();
        long expired = all.stream().filter(r -> r.getStatus() == DisclosureRequestStatus.EXPIRED).count();

        return new VerifierDashboardResponse(
                UserResponse.from(verifier),
                all.size(),
                pending,
                approved,
                rejected,
                expired,
                responses
        );
    }

    @Transactional
    public DisclosureRequestResponse getVerifierRequest(Long requestId, User verifier) {
        DisclosureRequest request = findRequestOrThrow(requestId);
        if (!request.getVerifier().getId().equals(verifier.getId())) {
            throw new AccessDeniedException("Verifiers can only access their own disclosure requests");
        }
        refreshExpiryIfNeeded(request);
        return toResponse(request);
    }

    @Transactional
    public List<DisclosureRequestResponse> getStudentRequests(User student) {
        List<DisclosureRequest> all = disclosureRepository.findByStudentIdOrderByCreatedAtDesc(student.getId());
        all.forEach(this::refreshExpiryIfNeeded);
        return all.stream().map(this::toResponse).toList();
    }

    @Transactional
    public DisclosureRequestResponse approveRequest(Long requestId, Integer consentDurationHours, User student) {
        DisclosureRequest request = findRequestOrThrow(requestId);
        if (!request.getStudent().getId().equals(student.getId())) {
            throw new AccessDeniedException("Students can only approve their own disclosure requests");
        }

        refreshExpiryIfNeeded(request);
        if (request.getStatus() != DisclosureRequestStatus.PENDING) {
            throw new IllegalStateException("Cannot approve request with status: " + request.getStatus());
        }

        String fullSdJwt = credentialIssuanceService.decryptFullSdJwtForOwner(request.getCredential(), student);
        String selectivePresentation = sdJwtService.buildSelectivePresentation(
                fullSdJwt,
                request.getRequestedClaims()
        );

        int durationHours = consentDurationHours != null ? consentDurationHours : 24;
        Instant now = Instant.now();

        request.setEncryptedPresentationSdJwt(encryptionService.encryptString(selectivePresentation));
        request.setStatus(DisclosureRequestStatus.APPROVED);
        request.setRespondedAt(now);
        request.setConsentExpiresAt(now.plus(durationHours, ChronoUnit.HOURS));
        request.setRejectionReason(null);

        DisclosureRequest saved = disclosureRepository.save(request);
        auditLogService.recordAction(
                "DISCLOSURE_APPROVED",
                student.getEmail(),
                request.getVerifier(),
                "Approved selective disclosure " + saved.getRequestCode() + " for claims "
                        + saved.getRequestedClaims()
        );
        return toResponse(saved);
    }

    @Transactional
    public DisclosureRequestResponse rejectRequest(Long requestId, String reason, User student) {
        DisclosureRequest request = findRequestOrThrow(requestId);
        if (!request.getStudent().getId().equals(student.getId())) {
            throw new AccessDeniedException("Students can only reject their own disclosure requests");
        }

        refreshExpiryIfNeeded(request);
        if (request.getStatus() != DisclosureRequestStatus.PENDING) {
            throw new IllegalStateException("Cannot reject request with status: " + request.getStatus());
        }

        String normalizedReason = reason == null || reason.isBlank()
                ? "Declined by student"
                : reason.trim();

        request.setStatus(DisclosureRequestStatus.REJECTED);
        request.setRespondedAt(Instant.now());
        request.setRejectionReason(normalizedReason);
        request.setEncryptedPresentationSdJwt(null);

        DisclosureRequest saved = disclosureRepository.save(request);
        auditLogService.recordAction(
                "DISCLOSURE_REJECTED",
                student.getEmail(),
                request.getVerifier(),
                "Rejected selective disclosure " + saved.getRequestCode() + ": " + normalizedReason
        );
        return toResponse(saved);
    }

    @Transactional
    public DisclosureVerificationResponse verifyPresentation(Long requestId, User verifier) {
        DisclosureRequest request = findRequestOrThrow(requestId);
        if (!request.getVerifier().getId().equals(verifier.getId())) {
            throw new AccessDeniedException("Verifiers can only verify their own disclosure requests");
        }

        refreshExpiryIfNeeded(request);
        if (request.getStatus() != DisclosureRequestStatus.APPROVED) {
            throw new IllegalStateException("Cannot verify presentation when status is " + request.getStatus());
        }

        AcademicCredential credential = request.getCredential();
        String presentationSdJwt = encryptionService.decryptString(request.getEncryptedPresentationSdJwt());

        InstitutionSigningKey signingKey = institutionKeyService.findByKeyIdOrThrow(credential.getSigningKeyId());
        PublicKey publicKey = institutionKeyService.parsePublicKey(signingKey);

        SdJwtService.SdJwtVerificationResult result = sdJwtService.verifyPresentation(
                presentationSdJwt,
                publicKey,
                signingKey.getKeyId()
        );

        boolean credentialActive = credential.getStatus() == CredentialStatus.ISSUED;
        boolean issuerTrusted = credential.getInstitution().isTrustedIssuer()
                && credential.getInstitution().getStatus() == AccountStatus.ACTIVE
                && credentialActive;

        boolean overallValid = result.cryptographicallyValid() && issuerTrusted;
        String errorMessage = !credentialActive
                ? "Credential has been revoked by the issuing institution"
                : result.errorMessage();
        Instant now = Instant.now();
        request.setVerifiedAt(now);
        disclosureRepository.save(request);

        Map<String, String> disclosedMap = credentialActive ? toStringMap(result.disclosedClaims()) : Map.of();
        int undisclosedCount = Math.max(0, result.totalSignedDigestCount() - disclosedMap.size());

        auditLogService.recordAction(
                "DISCLOSURE_VERIFIED",
                verifier.getEmail(),
                credential.getStudent(),
                "Verified selective disclosure " + request.getRequestCode()
                        + " (valid=" + overallValid + ", disclosed=" + disclosedMap.keySet() + ")"
        );

        return new DisclosureVerificationResponse(
                request.getId(),
                request.getRequestCode(),
                credential.getCredentialId(),
                overallValid,
                result.signatureValid(),
                result.digestMatchValid(),
                issuerTrusted,
                credential.getInstitutionName(),
                signingKey.getKeyId(),
                "Ed25519 / SD-JWT (SHA-256)",
                disclosedMap,
                undisclosedCount,
                now,
                errorMessage
        );
    }

    private void refreshExpiryIfNeeded(DisclosureRequest request) {
        Instant now = Instant.now();
        boolean expired = false;
        if (request.getStatus() == DisclosureRequestStatus.PENDING
                && request.getExpiresAt() != null
                && now.isAfter(request.getExpiresAt())) {
            expired = true;
        } else if (request.getStatus() == DisclosureRequestStatus.APPROVED
                && request.getConsentExpiresAt() != null
                && now.isAfter(request.getConsentExpiresAt())) {
            expired = true;
        }

        if (expired) {
            request.setStatus(DisclosureRequestStatus.EXPIRED);
            request.setEncryptedPresentationSdJwt(null);
            disclosureRepository.save(request);
            auditLogService.recordAction(
                    "DISCLOSURE_EXPIRED",
                    "SYSTEM",
                    request.getStudent(),
                    "Disclosure request " + request.getRequestCode() + " expired"
            );
        }
    }

    private DisclosureRequestResponse toResponse(DisclosureRequest request) {
        Map<String, String> disclosedClaims = Map.of();
        boolean hasPresentation = false;

        if (request.getStatus() == DisclosureRequestStatus.APPROVED
                && request.getEncryptedPresentationSdJwt() != null
                && request.getCredential().getStatus() == CredentialStatus.ISSUED) {
            try {
                String presentationSdJwt = encryptionService.decryptString(request.getEncryptedPresentationSdJwt());
                InstitutionSigningKey signingKey = institutionKeyService.findByKeyIdOrThrow(
                        request.getCredential().getSigningKeyId()
                );
                PublicKey publicKey = institutionKeyService.parsePublicKey(signingKey);
                SdJwtService.SdJwtVerificationResult result = sdJwtService.verifyPresentation(
                        presentationSdJwt,
                        publicKey,
                        signingKey.getKeyId()
                );
                if (result.cryptographicallyValid()) {
                    disclosedClaims = toStringMap(result.disclosedClaims());
                    hasPresentation = true;
                }
            } catch (Exception ignored) {
                disclosedClaims = Map.of();
            }
        }

        return new DisclosureRequestResponse(
                request.getId(),
                request.getRequestCode(),
                request.getCredential().getCredentialId(),
                request.getStatus(),
                request.getRequestedClaims(),
                request.getPurpose(),
                request.getVerifier().getFullName(),
                request.getVerifier().getEmail(),
                request.getVerifier().getOrganizationName(),
                request.getExpiresAt(),
                request.getConsentExpiresAt(),
                request.getRespondedAt(),
                request.getRejectionReason(),
                request.getVerifiedAt(),
                request.getCreatedAt(),
                hasPresentation,
                disclosedClaims
        );
    }

    private Map<String, String> toStringMap(Map<CredentialClaim, String> claims) {
        Map<String, String> map = new LinkedHashMap<>();
        if (claims != null) {
            for (Map.Entry<CredentialClaim, String> entry : claims.entrySet()) {
                map.put(entry.getKey().getKey(), entry.getValue());
            }
        }
        return map;
    }

    private DisclosureRequest findRequestOrThrow(Long id) {
        return disclosureRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Disclosure request not found"));
    }

    private String generateUniqueRequestCode() {
        int year = Year.now(ZoneOffset.UTC).getValue();
        for (int attempt = 0; attempt < 10; attempt++) {
            byte[] randomBytes = new byte[4];
            secureRandom.nextBytes(randomBytes);
            String candidate = "REQ-" + year + "-" + HexFormat.of().withUpperCase().formatHex(randomBytes);
            if (!disclosureRepository.existsByRequestCode(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate a unique disclosure request code");
    }
}
