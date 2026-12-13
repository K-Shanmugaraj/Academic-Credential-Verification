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

import com.acvs.entity.Role;
import com.acvs.entity.ShareLink;
import com.acvs.repository.AcademicCredentialRepository;
import com.acvs.repository.AuditLogRepository;
import com.acvs.repository.DisclosureRequestRepository;
import com.acvs.repository.InstitutionSigningKeyRepository;
import com.acvs.repository.ShareLinkRepository;
import com.acvs.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ShareLinkIntegrationTest {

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
    private ShareLinkRepository shareLinkRepository;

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
    void qrShareLinkResolvesAndDisclosesOnlyRequestedAndApprovedClaimsExcludingCgpa() throws Exception {
        String instToken = createApprovedInstitutionAndLogin("NIT", "reg@nit.edu");
        String studentToken = registerAndGetToken("Alice", "alice@nit.edu", Role.STUDENT);
        String bobToken = registerAndGetToken("Bob", "bob@nit.edu", Role.STUDENT);
        String verifierToken = registerAndGetToken("HR", "hr@acme.com", Role.VERIFIER);

        String credentialId = issueCredential(instToken, "alice@nit.edu");

        // Bob cannot create a share link for Alice's credential
        mockMvc.perform(post("/api/student/credentials/" + credentialId + "/share-links")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden());

        // Student with zero share links receives 200 OK and empty array
        mockMvc.perform(get("/api/student/share-links")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Alice creates an expiring share link
        MvcResult shareRes = mockMvc.perform(post("/api/student/credentials/" + credentialId + "/share-links")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expiryHours\":24}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.credentialId").value(credentialId))
                .andReturn();

        JsonNode shareJson = objectMapper.readTree(shareRes.getResponse().getContentAsString());
        String shareToken = shareJson.get("shareToken").asText();
        Long shareLinkId = shareJson.get("id").asLong();

        // Share token must not embed claims or private keys
        assertThat(shareToken).doesNotContain("9.15").doesNotContain("B.Tech");

        // Student with existing share link receives 200 OK with populated summary
        mockMvc.perform(get("/api/student/share-links")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].credentialId").value(credentialId))
                .andExpect(jsonPath("$[0].active").value(true));

        // Verifier resolves share link -> receives reference only, no student claims
        mockMvc.perform(get("/api/verifier/share-links/" + shareToken)
                        .header("Authorization", "Bearer " + verifierToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.credentialId").value(credentialId))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.cgpa").doesNotExist());

        // Verifier requests ONLY DEGREE and DEPARTMENT (not CGPA)
        MvcResult reqRes = mockMvc.perform(post("/api/verifier/share-links/" + shareToken + "/disclosure-requests")
                        .header("Authorization", "Bearer " + verifierToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "requestedClaims", List.of("DEGREE", "DEPARTMENT"),
                                "purpose", "QR Verification"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();
        Long requestId = objectMapper.readTree(reqRes.getResponse().getContentAsString()).get("id").asLong();

        // Student approves
        mockMvc.perform(post("/api/student/disclosure-requests/" + requestId + "/approve")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());

        // Verifier verifies: ONLY DEGREE and DEPARTMENT disclosed, CGPA strictly omitted
        mockMvc.perform(post("/api/verifier/disclosure-requests/" + requestId + "/verify")
                        .header("Authorization", "Bearer " + verifierToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cryptographicallyValid").value(true))
                .andExpect(jsonPath("$.disclosedClaims.degree").value("B.Tech"))
                .andExpect(jsonPath("$.disclosedClaims.department").value("Computer Science"))
                .andExpect(jsonPath("$.disclosedClaims.cgpa").doesNotExist())
                .andExpect(jsonPath("$.disclosedClaims.registrationNumber").doesNotExist());

        // Student revokes share link -> verifier can no longer resolve it
        mockMvc.perform(post("/api/student/share-links/" + shareLinkId + "/revoke")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revoked").value(true))
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(get("/api/verifier/share-links/" + shareToken)
                        .header("Authorization", "Bearer " + verifierToken))
                .andExpect(status().isBadRequest());

        assertThat(auditLogRepository.searchLogs("SHARE_LINK_CREATED", null)).hasSize(1);
        assertThat(auditLogRepository.searchLogs("SHARE_LINK_REVOKED", null)).hasSize(1);
    }

    @Test
    void expiredShareLinkIsRejected() throws Exception {
        String instToken = createApprovedInstitutionAndLogin("IIT", "reg@iit.edu");
        String studentToken = registerAndGetToken("Alice", "alice@iit.edu", Role.STUDENT);
        String verifierToken = registerAndGetToken("HR", "hr@iit.com", Role.VERIFIER);
        String credentialId = issueCredential(instToken, "alice@iit.edu");

        MvcResult shareRes = mockMvc.perform(post("/api/student/credentials/" + credentialId + "/share-links")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andReturn();
        String shareToken = objectMapper.readTree(shareRes.getResponse().getContentAsString())
                .get("shareToken").asText();

        ShareLink link = shareLinkRepository.findByShareToken(shareToken).orElseThrow();
        link.setExpiresAt(Instant.now().minus(1, ChronoUnit.MINUTES));
        shareLinkRepository.save(link);

        mockMvc.perform(get("/api/verifier/share-links/" + shareToken)
                        .header("Authorization", "Bearer " + verifierToken))
                .andExpect(status().isBadRequest());
    }

    private String issueCredential(String institutionToken, String studentEmail) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/institution/credentials")
                        .header("Authorization", "Bearer " + institutionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "studentEmail", studentEmail,
                                "studentName", "Alice",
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
        return objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .get("accessToken").asText();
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
