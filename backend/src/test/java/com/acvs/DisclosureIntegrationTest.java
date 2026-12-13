package com.acvs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.acvs.crypto.AesGcmEncryptionService;
import com.acvs.entity.DisclosureRequest;
import com.acvs.entity.Role;
import com.acvs.repository.AcademicCredentialRepository;
import com.acvs.repository.AuditLogRepository;
import com.acvs.repository.DisclosureRequestRepository;
import com.acvs.repository.InstitutionSigningKeyRepository;
import com.acvs.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DisclosureIntegrationTest {

    private static final String PROVISIONING_SECRET = "test-provisioning-secret-value";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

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
    private AesGcmEncryptionService encryptionService;

    @BeforeEach
    void cleanDatabase() {
        disclosureRepository.deleteAll();
        credentialRepository.deleteAll();
        signingKeyRepository.deleteAll();
        auditLogRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void selectiveDisclosureApprovesVerifiesAndHidesUndisclosedClaims() throws Exception {
        String institutionToken = createApprovedInstitutionAndLogin("MIT", "registrar@mit.edu");
        String studentToken = registerAndGetToken("Alice Student", "alice@student.edu", Role.STUDENT);
        String verifierToken = registerAndGetToken("HR Verifier", "hr@acme.com", Role.VERIFIER);

        String credentialId = issueCredential(institutionToken, "alice@student.edu");

        // Verifier requests only DEGREE and GRADUATION_YEAR
        String requestPayload = objectMapper.writeValueAsString(Map.of(
                "credentialId", credentialId,
                "requestedClaims", List.of("DEGREE", "GRADUATION_YEAR"),
                "purpose", "Software Engineer background verification",
                "expiryHours", 48
        ));

        MvcResult createResult = mockMvc.perform(post("/api/verifier/disclosure-requests")
                        .header("Authorization", "Bearer " + verifierToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.disclosedClaims").isEmpty())
                .andReturn();

        Long requestId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .get("id").asLong();

        // Student sees incoming request
        mockMvc.perform(get("/api/student/disclosure-requests")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].verifierEmail").value("hr@acme.com"));

        // Student approves request
        mockMvc.perform(post("/api/student/disclosure-requests/" + requestId + "/approve")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"consentDurationHours\":24}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.hasPresentation").value(true));

        // Verifier verifies cryptographically: only DEGREE and GRADUATION_YEAR disclosed
        mockMvc.perform(post("/api/verifier/disclosure-requests/" + requestId + "/verify")
                        .header("Authorization", "Bearer " + verifierToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cryptographicallyValid").value(true))
                .andExpect(jsonPath("$.signatureValid").value(true))
                .andExpect(jsonPath("$.digestMatchValid").value(true))
                .andExpect(jsonPath("$.issuerTrusted").value(true))
                .andExpect(jsonPath("$.undisclosedClaimCount").value(5))
                .andExpect(jsonPath("$.disclosedClaims.degree").value("B.Tech"))
                .andExpect(jsonPath("$.disclosedClaims.graduationYear").value("2026"))
                .andExpect(jsonPath("$.disclosedClaims.cgpa").doesNotExist())
                .andExpect(jsonPath("$.disclosedClaims.registrationNumber").doesNotExist());

        assertThat(auditLogRepository.searchLogs("DISCLOSURE_VERIFIED", null)).hasSize(1);
    }

    @Test
    void rejectedAndExpiredRequestsDoNotDiscloseClaimsAndEnforceOwnership() throws Exception {
        String institutionToken = createApprovedInstitutionAndLogin("NIT", "dean@nit.edu");
        String aliceToken = registerAndGetToken("Alice", "alice@nit.edu", Role.STUDENT);
        String bobToken = registerAndGetToken("Bob", "bob@nit.edu", Role.STUDENT);
        String verifier1Token = registerAndGetToken("Verifier One", "v1@corp.com", Role.VERIFIER);
        String verifier2Token = registerAndGetToken("Verifier Two", "v2@corp.com", Role.VERIFIER);

        String credentialId = issueCredential(institutionToken, "alice@nit.edu");

        MvcResult createResult = mockMvc.perform(post("/api/verifier/disclosure-requests")
                        .header("Authorization", "Bearer " + verifier1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "credentialId", credentialId,
                                "requestedClaims", List.of("CGPA"),
                                "purpose", "Scholarship check"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        Long requestId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .get("id").asLong();

        // Cross-student and cross-verifier isolation
        mockMvc.perform(post("/api/student/disclosure-requests/" + requestId + "/approve")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/verifier/disclosure-requests/" + requestId)
                        .header("Authorization", "Bearer " + verifier2Token))
                .andExpect(status().isForbidden());

        // Student rejects request -> no claims disclosed, verify fails
        mockMvc.perform(post("/api/student/disclosure-requests/" + requestId + "/reject")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Not sharing CGPA\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.disclosedClaims").isEmpty());

        mockMvc.perform(post("/api/verifier/disclosure-requests/" + requestId + "/verify")
                        .header("Authorization", "Bearer " + verifier1Token))
                .andExpect(status().isBadRequest());

        // Expired request cannot be approved
        MvcResult expiringResult = mockMvc.perform(post("/api/verifier/disclosure-requests")
                        .header("Authorization", "Bearer " + verifier1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "credentialId", credentialId,
                                "requestedClaims", List.of("DEGREE"),
                                "purpose", "Expired check"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        Long expiringId = objectMapper.readTree(expiringResult.getResponse().getContentAsString())
                .get("id").asLong();

        DisclosureRequest entity = disclosureRepository.findById(expiringId).orElseThrow();
        entity.setExpiresAt(Instant.now().minus(1, ChronoUnit.HOURS));
        disclosureRepository.save(entity);

        mockMvc.perform(post("/api/student/disclosure-requests/" + expiringId + "/approve")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    void tamperedPresentationIsRejectedDuringVerification() throws Exception {
        String institutionToken = createApprovedInstitutionAndLogin("IIT", "reg@iit.edu");
        String studentToken = registerAndGetToken("Alice", "alice@iit.edu", Role.STUDENT);
        String verifierToken = registerAndGetToken("Verifier", "v@iit.com", Role.VERIFIER);

        String credentialId = issueCredential(institutionToken, "alice@iit.edu");

        MvcResult createResult = mockMvc.perform(post("/api/verifier/disclosure-requests")
                        .header("Authorization", "Bearer " + verifierToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "credentialId", credentialId,
                                "requestedClaims", List.of("DEGREE"),
                                "purpose", "Tamper test"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        Long requestId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .get("id").asLong();

        mockMvc.perform(post("/api/student/disclosure-requests/" + requestId + "/approve")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());

        DisclosureRequest approved = disclosureRepository.findById(requestId).orElseThrow();
        String original = encryptionService.decryptString(approved.getEncryptedPresentationSdJwt());
        String[] parts = original.split("~", -1);
        String tamperedJwt = parts[0].substring(0, parts[0].length() - 4) + "ZZZZ";
        approved.setEncryptedPresentationSdJwt(encryptionService.encryptString(tamperedJwt + "~" + parts[1] + "~"));
        disclosureRepository.save(approved);

        mockMvc.perform(post("/api/verifier/disclosure-requests/" + requestId + "/verify")
                        .header("Authorization", "Bearer " + verifierToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cryptographicallyValid").value(false))
                .andExpect(jsonPath("$.signatureValid").value(false));
    }

    private String issueCredential(String institutionToken, String studentEmail) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/institution/credentials")
                        .header("Authorization", "Bearer " + institutionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "studentEmail", studentEmail,
                                "studentName", "Alice Student",
                                "registrationNumber", "21CS1001",
                                "degree", "B.Tech",
                                "department", "Computer Science",
                                "graduationYear", 2026,
                                "cgpa", 9.15,
                                "issueDate", "2026-05-20"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("credentialId").asText();
    }

    private String createApprovedInstitutionAndLogin(String orgName, String email) throws Exception {
        MvcResult appResult = mockMvc.perform(post("/api/auth/institution-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Registrar",
                                "email", email,
                                "password", "InstPass#2026",
                                "organizationName", orgName
                        ))))
                .andExpect(status().isAccepted())
                .andReturn();

        Long id = objectMapper.readTree(appResult.getResponse().getContentAsString())
                .get("user").get("id").asLong();

        mockMvc.perform(post("/api/provisioning/institutions/" + id + "/approve")
                        .header("X-Provisioning-Secret", PROVISIONING_SECRET))
                .andExpect(status().isOk());

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", "InstPass#2026"
                        ))))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode body = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        return body.get("accessToken").asText();
    }

    private String registerAndGetToken(String name, String email, Role role) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", name,
                                "email", email,
                                "password", "UserPass#2026",
                                "role", role.name()
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("accessToken").asText();
    }
}
