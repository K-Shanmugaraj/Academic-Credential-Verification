package com.acvs;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import com.acvs.crypto.AesGcmEncryptionService;
import com.acvs.dto.CreateDisclosureRequest;
import com.acvs.dto.CredentialResponse;
import com.acvs.dto.DisclosureRequestResponse;
import com.acvs.dto.DisclosureVerificationResponse;
import com.acvs.dto.IssueCredentialRequest;
import com.acvs.dto.ShareLinkResolutionResponse;
import com.acvs.dto.ShareLinkResponse;
import com.acvs.entity.AcademicCredential;
import com.acvs.entity.AccountStatus;
import com.acvs.entity.CredentialClaim;
import com.acvs.entity.Role;
import com.acvs.entity.User;
import com.acvs.repository.AcademicCredentialRepository;
import com.acvs.repository.AuditLogRepository;
import com.acvs.repository.DisclosureRequestRepository;
import com.acvs.repository.InstitutionSigningKeyRepository;
import com.acvs.repository.ShareLinkRepository;
import com.acvs.repository.UserRepository;
import com.acvs.service.CredentialIssuanceService;
import com.acvs.service.DisclosureService;
import com.acvs.service.ShareService;

@SpringBootTest
@ActiveProfiles("test")
class PerformanceEvaluationTest {

    private static final int SAMPLE_SIZE = 20;

    @Autowired
    private UserRepository userRepository;
    @Autowired
    private AuditLogRepository auditLogRepository;
    @Autowired
    private InstitutionSigningKeyRepository signingKeyRepository;
    @Autowired
    private AcademicCredentialRepository credentialRepository;
    @Autowired
    private DisclosureRequestRepository disclosureRepository;
    @Autowired
    private ShareLinkRepository shareLinkRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private CredentialIssuanceService issuanceService;
    @Autowired
    private DisclosureService disclosureService;
    @Autowired
    private ShareService shareService;
    @Autowired
    private AesGcmEncryptionService encryptionService;

    @BeforeEach
    void cleanDatabase() {
        shareLinkRepository.deleteAll();
        disclosureRepository.deleteAll();
        credentialRepository.deleteAll();
        signingKeyRepository.deleteAll();
        auditLogRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void measureEndToEndLatenciesStorageAndConcurrency() throws Exception {
        User institution = createUser("Registrar", "reg@perf.edu", Role.INSTITUTION, true, "Perf University");
        User student = createUser("Student", "student@perf.edu", Role.STUDENT, false, null);
        User verifier = createUser("Verifier", "verifier@perf.com", Role.VERIFIER, false, "Perf Corp");

        // Warm-up issuance (generates Ed25519 keypair once)
        CredentialResponse warmup = issuanceService.issueCredential(buildIssueRequest(student.getEmail(), 0), institution);
        assertThat(warmup.cryptographicallyVerified()).isTrue();

        // 1. Credential Issuance Latency
        List<Double> issuanceMs = new ArrayList<>();
        List<String> credentialIds = new ArrayList<>();
        for (int i = 1; i <= SAMPLE_SIZE; i++) {
            long start = System.nanoTime();
            CredentialResponse res = issuanceService.issueCredential(buildIssueRequest(student.getEmail(), i), institution);
            long elapsed = System.nanoTime() - start;
            issuanceMs.add(elapsed / 1_000_000.0);
            credentialIds.add(res.credentialId());
        }

        // 2. Credential Verification Latency (student read + full Ed25519/SHA-256 verification)
        List<Double> verificationMs = new ArrayList<>();
        for (String credId : credentialIds) {
            long start = System.nanoTime();
            CredentialResponse res = issuanceService.getStudentCredentialByCredentialId(credId, student);
            long elapsed = System.nanoTime() - start;
            assertThat(res.cryptographicallyVerified()).isTrue();
            verificationMs.add(elapsed / 1_000_000.0);
        }

        // 3. Selective Disclosure Approval + Verification Latency
        List<Double> disclosureApproveMs = new ArrayList<>();
        List<Double> disclosureVerifyMs = new ArrayList<>();
        List<Long> approvedRequestIds = new ArrayList<>();
        for (String credId : credentialIds) {
            DisclosureRequestResponse req = disclosureService.createRequest(
                    new CreateDisclosureRequest(credId, Set.of(CredentialClaim.DEGREE, CredentialClaim.GRADUATION_YEAR), "Perf eval", 24),
                    verifier
            );
            long startApprove = System.nanoTime();
            disclosureService.approveRequest(req.id(), 24, student);
            disclosureApproveMs.add((System.nanoTime() - startApprove) / 1_000_000.0);

            long startVerify = System.nanoTime();
            DisclosureVerificationResponse ver = disclosureService.verifyPresentation(req.id(), verifier);
            disclosureVerifyMs.add((System.nanoTime() - startVerify) / 1_000_000.0);
            assertThat(ver.cryptographicallyValid()).isTrue();
            approvedRequestIds.add(req.id());
        }

        // 4. QR/Share-Link Resolution Latency
        ShareLinkResponse shareLink = shareService.createShareLink(credentialIds.get(0), 24, student);
        List<Double> shareResolveMs = new ArrayList<>();
        for (int i = 0; i < SAMPLE_SIZE; i++) {
            long start = System.nanoTime();
            ShareLinkResolutionResponse resolved = shareService.resolveForVerifier(shareLink.shareToken(), verifier);
            shareResolveMs.add((System.nanoTime() - start) / 1_000_000.0);
            assertThat(resolved.active()).isTrue();
        }

        // 5. Storage & Communication Overhead
        AcademicCredential sampleCred = credentialRepository.findByCredentialId(credentialIds.get(0)).orElseThrow();
        String fullSdJwt = encryptionService.decryptString(sampleCred.getEncryptedSdJwt());
        int fullSdJwtBytes = fullSdJwt.getBytes(StandardCharsets.UTF_8).length;
        int encryptedDbBytes = sampleCred.getEncryptedSdJwt().getBytes(StandardCharsets.UTF_8).length;
        String selectivePres = disclosureRepository.findById(approvedRequestIds.get(0)).orElseThrow().getEncryptedPresentationSdJwt();
        int selectivePlainBytes = encryptionService.decryptString(selectivePres).getBytes(StandardCharsets.UTF_8).length;

        // 6. Concurrent Verification Throughput (1, 5, 10 threads)
        double conc1 = runConcurrentVerifications(approvedRequestIds.get(0), verifier, 1, 10);
        double conc5 = runConcurrentVerifications(approvedRequestIds.get(0), verifier, 5, 20);
        double conc10 = runConcurrentVerifications(approvedRequestIds.get(0), verifier, 10, 30);

        System.out.println("[PERF_METRICS] SAMPLE_SIZE=" + SAMPLE_SIZE);
        System.out.printf("[PERF_METRICS] ISSUANCE_MS avg=%.2f min=%.2f max=%.2f%n", avg(issuanceMs), min(issuanceMs), max(issuanceMs));
        System.out.printf("[PERF_METRICS] CRED_VERIFY_MS avg=%.2f min=%.2f max=%.2f%n", avg(verificationMs), min(verificationMs), max(verificationMs));
        System.out.printf("[PERF_METRICS] DISCLOSURE_APPROVE_MS avg=%.2f min=%.2f max=%.2f%n", avg(disclosureApproveMs), min(disclosureApproveMs), max(disclosureApproveMs));
        System.out.printf("[PERF_METRICS] DISCLOSURE_VERIFY_MS avg=%.2f min=%.2f max=%.2f%n", avg(disclosureVerifyMs), min(disclosureVerifyMs), max(disclosureVerifyMs));
        System.out.printf("[PERF_METRICS] SHARE_RESOLVE_MS avg=%.2f min=%.2f max=%.2f%n", avg(shareResolveMs), min(shareResolveMs), max(shareResolveMs));
        System.out.printf("[PERF_METRICS] PAYLOAD_BYTES fullSdJwt=%d encryptedDb=%d selective2Claims=%d%n", fullSdJwtBytes, encryptedDbBytes, selectivePlainBytes);
        System.out.printf("[PERF_METRICS] CONCURRENT_VERIFY_AVG_MS t1=%.2f t5=%.2f t10=%.2f%n", conc1, conc5, conc10);
    }

    private double runConcurrentVerifications(Long requestId, User verifier, int threads, int totalTasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Callable<Double>> tasks = new ArrayList<>();
            for (int i = 0; i < totalTasks; i++) {
                tasks.add(() -> {
                    long start = System.nanoTime();
                    DisclosureVerificationResponse res = disclosureService.verifyPresentation(requestId, verifier);
                    assertThat(res.cryptographicallyValid()).isTrue();
                    return (System.nanoTime() - start) / 1_000_000.0;
                });
            }
            List<Future<Double>> futures = pool.invokeAll(tasks);
            List<Double> results = new ArrayList<>();
            for (Future<Double> f : futures) {
                results.add(f.get());
            }
            return avg(results);
        } finally {
            pool.shutdown();
        }
    }

    private IssueCredentialRequest buildIssueRequest(String studentEmail, int idx) {
        return new IssueCredentialRequest(
                studentEmail,
                "Perf Student",
                "21CS" + (1000 + idx),
                "Perf University",
                "B.Tech",
                "Computer Science",
                2026,
                new BigDecimal("9.25"),
                LocalDate.of(2026, 5, 20)
        );
    }

    private User createUser(String name, String email, Role role, boolean trustedIssuer, String org) {
        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode("PerfPass#2026"));
        u.setRole(role);
        u.setStatus(AccountStatus.ACTIVE);
        u.setTrustedIssuer(trustedIssuer);
        u.setOrganizationName(org);
        return userRepository.save(u);
    }

    private double avg(List<Double> values) {
        return values.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
    }

    private double min(List<Double> values) {
        return values.stream().mapToDouble(Double::doubleValue).min().orElse(0.0);
    }

    private double max(List<Double> values) {
        return values.stream().mapToDouble(Double::doubleValue).max().orElse(0.0);
    }
}
