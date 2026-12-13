package com.acvs.service;

import java.math.RoundingMode;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.Year;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.acvs.crypto.AesGcmEncryptionService;
import com.acvs.crypto.SdJwtService;
import com.acvs.dto.CredentialResponse;
import com.acvs.dto.InstitutionDashboardResponse;
import com.acvs.dto.IssueCredentialRequest;
import com.acvs.dto.RegisteredStudentSummary;
import com.acvs.dto.StudentDashboardResponse;
import com.acvs.dto.UserResponse;
import com.acvs.entity.AcademicCredential;
import com.acvs.entity.AccountStatus;
import com.acvs.entity.CredentialClaim;
import com.acvs.entity.CredentialStatus;
import com.acvs.entity.InstitutionSigningKey;
import com.acvs.entity.Role;
import com.acvs.entity.User;
import com.acvs.exception.ResourceNotFoundException;
import com.acvs.repository.AcademicCredentialRepository;
import com.acvs.repository.UserRepository;

/**
 * Handles academic credential issuance, encrypted storage, and cryptographic verification.
 */
@Service
public class CredentialIssuanceService {

    private final AcademicCredentialRepository credentialRepository;
    private final UserRepository userRepository;
    private final InstitutionKeyService institutionKeyService;
    private final SdJwtService sdJwtService;
    private final AesGcmEncryptionService encryptionService;
    private final AuditLogService auditLogService;
    private final SecureRandom secureRandom = new SecureRandom();

    public CredentialIssuanceService(
            AcademicCredentialRepository credentialRepository,
            UserRepository userRepository,
            InstitutionKeyService institutionKeyService,
            SdJwtService sdJwtService,
            AesGcmEncryptionService encryptionService,
            AuditLogService auditLogService
    ) {
        this.credentialRepository = credentialRepository;
        this.userRepository = userRepository;
        this.institutionKeyService = institutionKeyService;
        this.sdJwtService = sdJwtService;
        this.encryptionService = encryptionService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public InstitutionDashboardResponse getInstitutionDashboard(User institution) {
        institutionKeyService.assertApprovedInstitution(institution);
        InstitutionSigningKey signingKey = institutionKeyService.getOrCreateActiveKey(institution);

        List<CredentialResponse> credentials = credentialRepository
                .findByInstitutionIdOrderByCreatedAtDesc(institution.getId())
                .stream()
                .map(this::toVerifiedResponse)
                .toList();

        long total = credentialRepository.countByInstitutionId(institution.getId());
        long active = credentialRepository.countByInstitutionIdAndStatus(institution.getId(), CredentialStatus.ISSUED);
        long revoked = credentialRepository.countByInstitutionIdAndStatus(institution.getId(), CredentialStatus.REVOKED);

        return new InstitutionDashboardResponse(
                UserResponse.from(institution),
                institutionKeyService.toResponse(signingKey),
                total,
                active,
                revoked,
                credentials
        );
    }

    @Transactional(readOnly = true)
    public List<RegisteredStudentSummary> searchActiveStudents(User institution, String search) {
        institutionKeyService.assertApprovedInstitution(institution);
        String trimmed = search == null ? null : search.trim();
        return userRepository.searchUsers(Role.STUDENT, AccountStatus.ACTIVE, trimmed)
                .stream()
                .map(student -> new RegisteredStudentSummary(
                        student.getId(),
                        student.getFullName(),
                        student.getEmail()
                ))
                .toList();
    }

    @Transactional
    public CredentialResponse issueCredential(IssueCredentialRequest request, User institution) {
        institutionKeyService.assertApprovedInstitution(institution);

        String studentEmail = request.studentEmail().trim().toLowerCase(Locale.ROOT);
        User student = userRepository.findByEmailIgnoreCase(studentEmail)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No registered student account found for email: " + studentEmail
                ));

        if (student.getRole() != Role.STUDENT || student.getStatus() != AccountStatus.ACTIVE) {
            throw new IllegalStateException("Credentials can only be issued to active STUDENT accounts");
        }

        String resolvedInstitutionName = resolveInstitutionName(request.institutionName(), institution);
        InstitutionSigningKey signingKey = institutionKeyService.getOrCreateActiveKey(institution);
        PrivateKey privateKey = institutionKeyService.loadPrivateKey(signingKey);

        String credentialId = generateUniqueCredentialId();
        String formattedCgpa = request.cgpa().setScale(2, RoundingMode.HALF_UP).toPlainString();

        Map<CredentialClaim, String> claims = new EnumMap<>(CredentialClaim.class);
        claims.put(CredentialClaim.STUDENT_NAME, request.studentName().trim());
        claims.put(CredentialClaim.REGISTRATION_NUMBER, request.registrationNumber().trim());
        claims.put(CredentialClaim.DEGREE, request.degree().trim());
        claims.put(CredentialClaim.DEPARTMENT, request.department().trim());
        claims.put(CredentialClaim.GRADUATION_YEAR, String.valueOf(request.graduationYear()));
        claims.put(CredentialClaim.CGPA, formattedCgpa);
        claims.put(CredentialClaim.ISSUE_DATE, request.issueDate().toString());

        SdJwtService.IssuedSdJwt issued = sdJwtService.issue(
                credentialId,
                institution.getId(),
                resolvedInstitutionName,
                student.getId(),
                signingKey.getKeyId(),
                privateKey,
                claims
        );

        AcademicCredential credential = new AcademicCredential();
        credential.setCredentialId(credentialId);
        credential.setInstitution(institution);
        credential.setStudent(student);
        credential.setStudentName(request.studentName().trim());
        credential.setRegistrationNumber(request.registrationNumber().trim());
        credential.setInstitutionName(resolvedInstitutionName);
        credential.setDegree(request.degree().trim());
        credential.setDepartment(request.department().trim());
        credential.setGraduationYear(request.graduationYear());
        credential.setCgpa(request.cgpa().setScale(2, RoundingMode.HALF_UP));
        credential.setIssueDate(request.issueDate());
        credential.setPayloadHash(issued.payloadSha256Hex());
        credential.setIssuerSignature(issued.issuerSignatureBase64Url());
        credential.setSigningKeyId(signingKey.getKeyId());
        credential.setEncryptedSdJwt(encryptionService.encryptString(issued.fullSdJwt()));
        credential.setStatus(CredentialStatus.ISSUED);

        AcademicCredential saved = credentialRepository.save(credential);
        auditLogService.recordAction(
                "CREDENTIAL_ISSUED",
                institution.getEmail(),
                student,
                "Issued credential " + saved.getCredentialId() + " (" + saved.getDegree() + ")"
        );
        return toVerifiedResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<CredentialResponse> getInstitutionCredentials(User institution) {
        institutionKeyService.assertApprovedInstitution(institution);
        return credentialRepository.findByInstitutionIdOrderByCreatedAtDesc(institution.getId())
                .stream()
                .map(this::toVerifiedResponse)
                .toList();
    }

    @Transactional
    public CredentialResponse revokeCredential(String credentialId, String reason, User institution) {
        institutionKeyService.assertApprovedInstitution(institution);

        AcademicCredential credential = credentialRepository.findByCredentialId(credentialId)
                .orElseThrow(() -> new ResourceNotFoundException("Academic credential not found"));

        if (!credential.getInstitution().getId().equals(institution.getId())) {
            throw new AccessDeniedException("Institutions can only revoke credentials they issued");
        }

        if (credential.getStatus() == CredentialStatus.REVOKED) {
            throw new IllegalStateException("Credential is already revoked");
        }

        String normalizedReason = reason.trim();
        credential.setStatus(CredentialStatus.REVOKED);
        credential.setRevocationReason(normalizedReason);
        credential.setRevokedAt(Instant.now());
        credential.setRevokedBy(institution.getEmail());

        AcademicCredential saved = credentialRepository.save(credential);
        auditLogService.recordAction(
                "CREDENTIAL_REVOKED",
                institution.getEmail(),
                credential.getStudent(),
                "Revoked credential " + saved.getCredentialId() + ": " + normalizedReason
        );
        return toVerifiedResponse(saved);
    }

    @Transactional(readOnly = true)
    public StudentDashboardResponse getStudentDashboard(User student) {
        List<CredentialResponse> credentials = getStudentCredentials(student);
        long verifiedCount = credentials.stream().filter(CredentialResponse::cryptographicallyVerified).count();
        return new StudentDashboardResponse(
                UserResponse.from(student),
                credentials.size(),
                verifiedCount,
                credentials
        );
    }

    @Transactional(readOnly = true)
    public List<CredentialResponse> getStudentCredentials(User student) {
        return credentialRepository.findByStudentIdOrderByCreatedAtDesc(student.getId())
                .stream()
                .map(this::toVerifiedResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CredentialResponse getStudentCredentialByCredentialId(String credentialId, User student) {
        AcademicCredential credential = credentialRepository.findByCredentialId(credentialId)
                .orElseThrow(() -> new ResourceNotFoundException("Academic credential not found"));

        if (!credential.getStudent().getId().equals(student.getId())) {
            throw new AccessDeniedException("Students can only access their own credentials");
        }
        return toVerifiedResponse(credential);
    }

    @Transactional(readOnly = true)
    public String decryptFullSdJwtForOwner(AcademicCredential credential, User student) {
        if (!credential.getStudent().getId().equals(student.getId())) {
            throw new AccessDeniedException("Students can only disclose their own credentials");
        }
        return encryptionService.decryptString(credential.getEncryptedSdJwt());
    }

    public CredentialResponse toVerifiedResponse(AcademicCredential credential) {
        boolean verified = false;
        String verificationNote;

        try {
            String fullSdJwt = encryptionService.decryptString(credential.getEncryptedSdJwt());
            String jwtPart = fullSdJwt.split("~", -1)[0];
            String recomputedHash = sdJwtService.sha256Hex(jwtPart);

            InstitutionSigningKey signingKey = institutionKeyService.findByKeyIdOrThrow(credential.getSigningKeyId());
            PublicKey publicKey = institutionKeyService.parsePublicKey(signingKey);
            SdJwtService.SdJwtVerificationResult sdJwtResult = sdJwtService.verifyPresentation(
                    fullSdJwt,
                    publicKey,
                    signingKey.getKeyId()
            );

            boolean hashMatches = recomputedHash.equals(credential.getPayloadHash());
            boolean issuerActive = credential.getInstitution().isTrustedIssuer()
                    && credential.getInstitution().getStatus() == AccountStatus.ACTIVE;

            verified = sdJwtResult.cryptographicallyValid() && hashMatches && issuerActive
                    && credential.getStatus() == CredentialStatus.ISSUED;

            if (!issuerActive) {
                verificationNote = "Issuer is no longer an active trusted institution";
            } else if (!hashMatches) {
                verificationNote = "SHA-256 integrity hash mismatch";
            } else if (!sdJwtResult.cryptographicallyValid()) {
                verificationNote = sdJwtResult.errorMessage();
            } else if (credential.getStatus() != CredentialStatus.ISSUED) {
                verificationNote = "Credential status is " + credential.getStatus();
            } else {
                verificationNote = "Ed25519 signature & SHA-256 SD-JWT digests verified";
            }
        } catch (Exception ex) {
            verificationNote = "Verification failed: " + ex.getMessage();
        }

        return new CredentialResponse(
                credential.getId(),
                credential.getCredentialId(),
                credential.getStudentName(),
                credential.getStudent().getEmail(),
                credential.getRegistrationNumber(),
                credential.getInstitutionName(),
                credential.getDegree(),
                credential.getDepartment(),
                credential.getGraduationYear(),
                credential.getCgpa(),
                credential.getIssueDate(),
                credential.getPayloadHash(),
                credential.getSigningKeyId(),
                "Ed25519",
                credential.getStatus(),
                credential.getRevocationReason(),
                credential.getRevokedAt(),
                credential.getRevokedBy(),
                verified,
                verificationNote,
                credential.getCreatedAt()
        );
    }

    private String resolveInstitutionName(String requestedName, User institution) {
        if (requestedName != null && !requestedName.isBlank()) {
            return requestedName.trim();
        }
        if (institution.getOrganizationName() != null && !institution.getOrganizationName().isBlank()) {
            return institution.getOrganizationName().trim();
        }
        throw new IllegalStateException("Institution organization name is required");
    }

    private String generateUniqueCredentialId() {
        int year = Year.now(ZoneOffset.UTC).getValue();
        for (int attempt = 0; attempt < 10; attempt++) {
            byte[] randomBytes = new byte[4];
            secureRandom.nextBytes(randomBytes);
            String candidate = "ACVS-" + year + "-" + HexFormat.of().withUpperCase().formatHex(randomBytes);
            if (!credentialRepository.existsByCredentialId(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate a unique credential ID");
    }
}
