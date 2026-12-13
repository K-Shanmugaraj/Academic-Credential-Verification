package com.acvs.service;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.acvs.dto.CreateDisclosureRequest;
import com.acvs.dto.CreateShareDisclosureRequest;
import com.acvs.dto.DisclosureRequestResponse;
import com.acvs.dto.ShareLinkResolutionResponse;
import com.acvs.dto.ShareLinkResponse;
import com.acvs.entity.AcademicCredential;
import com.acvs.entity.AccountStatus;
import com.acvs.entity.CredentialStatus;
import com.acvs.entity.Role;
import com.acvs.entity.ShareLink;
import com.acvs.entity.User;
import com.acvs.exception.ResourceNotFoundException;
import com.acvs.repository.AcademicCredentialRepository;
import com.acvs.repository.ShareLinkRepository;

/**
 * Manages revocable, expiring QR/link sharing references without exposing private keys or raw claims.
 */
@Service
public class ShareService {

    private static final Base64.Encoder B64_URL = Base64.getUrlEncoder().withoutPadding();

    private final ShareLinkRepository shareLinkRepository;
    private final AcademicCredentialRepository credentialRepository;
    private final DisclosureService disclosureService;
    private final AuditLogService auditLogService;
    private final SecureRandom secureRandom = new SecureRandom();

    public ShareService(
            ShareLinkRepository shareLinkRepository,
            AcademicCredentialRepository credentialRepository,
            DisclosureService disclosureService,
            AuditLogService auditLogService
    ) {
        this.shareLinkRepository = shareLinkRepository;
        this.credentialRepository = credentialRepository;
        this.disclosureService = disclosureService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public ShareLinkResponse createShareLink(String credentialId, Integer expiryHours, User student) {
        AcademicCredential credential = credentialRepository.findByCredentialId(credentialId)
                .orElseThrow(() -> new ResourceNotFoundException("Academic credential not found"));

        if (!credential.getStudent().getId().equals(student.getId())) {
            throw new AccessDeniedException("Students can only share their own credentials");
        }
        if (credential.getStatus() != CredentialStatus.ISSUED) {
            throw new IllegalStateException("Cannot create share link for a revoked credential");
        }

        int hours = expiryHours != null ? expiryHours : 24;
        ShareLink link = new ShareLink();
        link.setShareToken(generateUniqueToken());
        link.setCredential(credential);
        link.setStudent(student);
        link.setExpiresAt(Instant.now().plus(hours, ChronoUnit.HOURS));
        link.setRevoked(false);

        ShareLink saved = shareLinkRepository.save(link);
        auditLogService.recordAction(
                "SHARE_LINK_CREATED",
                student.getEmail(),
                student,
                "Created expiring share link for credential " + credential.getCredentialId()
        );
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ShareLinkResponse> getStudentShareLinks(User student) {
        return shareLinkRepository.findByStudentIdOrderByCreatedAtDesc(student.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public ShareLinkResponse revokeShareLink(Long shareLinkId, User student) {
        ShareLink link = shareLinkRepository.findById(shareLinkId)
                .orElseThrow(() -> new ResourceNotFoundException("Share link not found"));

        if (!link.getStudent().getId().equals(student.getId())) {
            throw new AccessDeniedException("Students can only revoke their own share links");
        }
        if (link.isRevoked()) {
            throw new IllegalStateException("Share link is already revoked");
        }

        link.setRevoked(true);
        link.setRevokedAt(Instant.now());
        ShareLink saved = shareLinkRepository.save(link);
        auditLogService.recordAction(
                "SHARE_LINK_REVOKED",
                student.getEmail(),
                student,
                "Revoked share link for credential " + link.getCredential().getCredentialId()
        );
        return toResponse(saved);
    }

    @Transactional
    public ShareLinkResolutionResponse resolveForVerifier(String shareToken, User verifier) {
        ShareLink link = validateActiveLinkForVerifier(shareToken, verifier);
        link.setAccessCount(link.getAccessCount() + 1);
        shareLinkRepository.save(link);

        auditLogService.recordAction(
                "SHARE_LINK_RESOLVED",
                verifier.getEmail(),
                link.getStudent(),
                "Resolved share link for credential " + link.getCredential().getCredentialId()
        );

        AcademicCredential credential = link.getCredential();
        return new ShareLinkResolutionResponse(
                link.getShareToken(),
                credential.getCredentialId(),
                credential.getInstitutionName(),
                credential.getStatus(),
                link.getExpiresAt(),
                true,
                "Active credential reference resolved. Request specific claims to obtain student consent."
        );
    }

    @Transactional
    public DisclosureRequestResponse createDisclosureFromShareToken(
            String shareToken,
            CreateShareDisclosureRequest request,
            User verifier
    ) {
        ShareLink link = validateActiveLinkForVerifier(shareToken, verifier);
        return disclosureService.createRequest(
                new CreateDisclosureRequest(
                        link.getCredential().getCredentialId(),
                        request.requestedClaims(),
                        request.purpose(),
                        request.expiryHours()
                ),
                verifier
        );
    }

    private ShareLink validateActiveLinkForVerifier(String shareToken, User verifier) {
        if (verifier.getRole() != Role.VERIFIER || verifier.getStatus() != AccountStatus.ACTIVE) {
            throw new AccessDeniedException("Only active VERIFIER accounts can resolve share links");
        }

        ShareLink link = shareLinkRepository.findByShareToken(shareToken.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Share link not found"));

        if (link.isRevoked()) {
            throw new IllegalStateException("Share link has been revoked by the student");
        }
        if (Instant.now().isAfter(link.getExpiresAt())) {
            throw new IllegalStateException("Share link has expired");
        }
        if (link.getCredential().getStatus() != CredentialStatus.ISSUED) {
            throw new IllegalStateException("Underlying credential has been revoked");
        }
        return link;
    }

    private ShareLinkResponse toResponse(ShareLink link) {
        AcademicCredential credential = link.getCredential();
        boolean active = !link.isRevoked()
                && Instant.now().isBefore(link.getExpiresAt())
                && credential.getStatus() == CredentialStatus.ISSUED;
        return new ShareLinkResponse(
                link.getId(),
                link.getShareToken(),
                credential.getCredentialId(),
                credential.getDegree(),
                credential.getInstitutionName(),
                link.getExpiresAt(),
                link.isRevoked(),
                link.getRevokedAt(),
                link.getAccessCount(),
                active,
                link.getCreatedAt()
        );
    }

    private String generateUniqueToken() {
        byte[] bytes = new byte[24];
        for (int attempt = 0; attempt < 10; attempt++) {
            secureRandom.nextBytes(bytes);
            String candidate = B64_URL.encodeToString(bytes);
            if (!shareLinkRepository.existsByShareToken(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate a unique share token");
    }
}
