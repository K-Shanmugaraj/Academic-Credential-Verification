package com.acvs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

import com.acvs.entity.AcademicCredential;
import com.acvs.entity.Role;
import com.acvs.repository.AcademicCredentialRepository;
import com.acvs.repository.AuditLogRepository;
import com.acvs.repository.InstitutionSigningKeyRepository;
import com.acvs.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CredentialIssuanceIntegrationTest {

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
    private AcademicCredentialRepository credentialRepository;

    @Autowired
    private InstitutionSigningKeyRepository signingKeyRepository;

    @BeforeEach
    void cleanDatabase() {
        credentialRepository.deleteAll();
        signingKeyRepository.deleteAll();
        auditLogRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void approvedInstitutionIssuesSignedCredentialAndOnlyOwningStudentCanViewIt() throws Exception {
        String institutionToken = createApprovedInstitutionAndLogin(
                "National Institute of Technology",
                "registrar@nit.edu"
        );
        String aliceToken = registerAndGetToken("Alice Student", "alice@student.edu", Role.STUDENT);
        String bobToken = registerAndGetToken("Bob Student", "bob@student.edu", Role.STUDENT);
        String verifierToken = registerAndGetToken("Employer Verifier", "hr@verifier.com", Role.VERIFIER);

        String issuePayload = objectMapper.writeValueAsString(Map.of(
                "studentEmail", "alice@student.edu",
                "studentName", "Alice Student",
                "registrationNumber", "21CS1001",
                "degree", "B.Tech",
                "department", "Computer Science",
                "graduationYear", 2026,
                "cgpa", 9.15,
                "issueDate", "2026-05-20"
        ));

        // Students and verifiers cannot issue credentials
        mockMvc.perform(post("/api/institution/credentials")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(issuePayload))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/institution/credentials")
                        .header("Authorization", "Bearer " + verifierToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(issuePayload))
                .andExpect(status().isForbidden());

        // Approved institution issues credential
        MvcResult issueResult = mockMvc.perform(post("/api/institution/credentials")
                        .header("Authorization", "Bearer " + institutionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(issuePayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.credentialId").isNotEmpty())
                .andExpect(jsonPath("$.studentName").value("Alice Student"))
                .andExpect(jsonPath("$.institutionName").value("National Institute of Technology"))
                .andExpect(jsonPath("$.signatureAlgorithm").value("Ed25519"))
                .andExpect(jsonPath("$.payloadHash").isNotEmpty())
                .andExpect(jsonPath("$.cryptographicallyVerified").value(true))
                .andReturn();

        String credentialId = objectMapper
                .readTree(issueResult.getResponse().getContentAsString())
                .get("credentialId").asText();

        // Stored SD-JWT is AES-256-GCM encrypted in MySQL, not plaintext JSON
        AcademicCredential stored = credentialRepository.findByCredentialId(credentialId).orElseThrow();
        assertThat(stored.getEncryptedSdJwt()).doesNotContain("B.Tech");
        assertThat(stored.getEncryptedSdJwt()).doesNotContain("9.15");

        // Institution dashboard shows updated counts and signing key
        mockMvc.perform(get("/api/institution/dashboard")
                        .header("Authorization", "Bearer " + institutionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIssuedCredentials").value(1))
                .andExpect(jsonPath("$.activeCredentials").value(1))
                .andExpect(jsonPath("$.signingKey.algorithm").value("Ed25519"))
                .andExpect(jsonPath("$.recentCredentials.length()").value(1));

        // Owning student (Alice) can view her credential with verified status
        mockMvc.perform(get("/api/student/dashboard")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCredentials").value(1))
                .andExpect(jsonPath("$.verifiedCredentials").value(1))
                .andExpect(jsonPath("$.credentials[0].credentialId").value(credentialId))
                .andExpect(jsonPath("$.credentials[0].cryptographicallyVerified").value(true));

        // Cross-student protection: Bob sees 0 credentials and gets 403 on Alice's credentialId
        mockMvc.perform(get("/api/student/credentials")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/student/credentials/" + credentialId)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void validatesIssuanceInputAndRejectsNonStudentRecipients() throws Exception {
        String institutionToken = createApprovedInstitutionAndLogin(
                "Tech University",
                "dean@tech.edu"
        );
        registerAndGetToken("Verifier User", "verifier@company.com", Role.VERIFIER);

        // Missing required fields -> 400
        mockMvc.perform(post("/api/institution/credentials")
                        .header("Authorization", "Bearer " + institutionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentEmail\":\"verifier@company.com\"}"))
                .andExpect(status().isBadRequest());

        // Issuing to a non-student role -> 400
        String nonStudentPayload = objectMapper.writeValueAsString(Map.of(
                "studentEmail", "verifier@company.com",
                "studentName", "Verifier User",
                "registrationNumber", "21VR001",
                "degree", "B.Sc",
                "department", "Physics",
                "graduationYear", 2025,
                "cgpa", 8.5,
                "issueDate", "2025-06-01"
        ));
        mockMvc.perform(post("/api/institution/credentials")
                        .header("Authorization", "Bearer " + institutionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nonStudentPayload))
                .andExpect(status().isBadRequest());
    }

    private String createApprovedInstitutionAndLogin(String orgName, String email) throws Exception {
        String applicationPayload = objectMapper.writeValueAsString(Map.of(
                "fullName", "Registrar",
                "email", email,
                "password", "InstPass#2026",
                "organizationName", orgName
        ));
        MvcResult appResult = mockMvc.perform(post("/api/auth/institution-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(applicationPayload))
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
        String payload = objectMapper.writeValueAsString(Map.of(
                "fullName", name,
                "email", email,
                "password", "UserPass#2026",
                "role", role.name()
        ));
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("accessToken").asText();
    }
}
