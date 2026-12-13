package com.acvs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
class RevocationIntegrationTest {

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
    void issuerCanRevokeOwnCredentialAndInvalidatesVerificationAndNewDisclosures() throws Exception {
        String inst1Token = createApprovedInstitutionAndLogin("Alpha Univ", "reg@alpha.edu");
        String inst2Token = createApprovedInstitutionAndLogin("Beta Univ", "reg@beta.edu");
        String studentToken = registerAndGetToken("Alice", "alice@alpha.edu", Role.STUDENT);
        String verifierToken = registerAndGetToken("HR", "hr@corp.com", Role.VERIFIER);

        String credentialId = issueCredential(inst1Token, "alice@alpha.edu");

        // Create and approve a disclosure request BEFORE revocation
        MvcResult reqRes = mockMvc.perform(post("/api/verifier/disclosure-requests")
                        .header("Authorization", "Bearer " + verifierToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "credentialId", credentialId,
                                "requestedClaims", List.of("DEGREE"),
                                "purpose", "Pre-revocation check"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        Long requestId = objectMapper.readTree(reqRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/student/disclosure-requests/" + requestId + "/approve")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());

        // Unauthorized revocation attempts
        mockMvc.perform(post("/api/institution/credentials/" + credentialId + "/revoke")
                        .header("Authorization", "Bearer " + inst2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Unauthorized attempt\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/institution/credentials/" + credentialId + "/revoke")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Student cannot revoke\"}"))
                .andExpect(status().isForbidden());

        // Blank reason -> 400
        mockMvc.perform(post("/api/institution/credentials/" + credentialId + "/revoke")
                        .header("Authorization", "Bearer " + inst1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"\"}"))
                .andExpect(status().isBadRequest());

        // Issuing institution revokes with mandatory reason
        mockMvc.perform(post("/api/institution/credentials/" + credentialId + "/revoke")
                        .header("Authorization", "Bearer " + inst1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Degree rescinded due to academic misconduct\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVOKED"))
                .andExpect(jsonPath("$.revocationReason").value("Degree rescinded due to academic misconduct"))
                .andExpect(jsonPath("$.revokedBy").value("reg@alpha.edu"))
                .andExpect(jsonPath("$.revokedAt").isNotEmpty())
                .andExpect(jsonPath("$.cryptographicallyVerified").value(false));

        // Student dashboard reflects REVOKED status
        mockMvc.perform(get("/api/student/credentials/" + credentialId)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVOKED"))
                .andExpect(jsonPath("$.cryptographicallyVerified").value(false));

        // Previously approved presentation is no longer valid
        mockMvc.perform(post("/api/verifier/disclosure-requests/" + requestId + "/verify")
                        .header("Authorization", "Bearer " + verifierToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cryptographicallyValid").value(false))
                .andExpect(jsonPath("$.issuerTrusted").value(false))
                .andExpect(jsonPath("$.disclosedClaims").isEmpty());

        // New disclosure requests for revoked credential are blocked
        mockMvc.perform(post("/api/verifier/disclosure-requests")
                        .header("Authorization", "Bearer " + verifierToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "credentialId", credentialId,
                                "requestedClaims", List.of("DEGREE"),
                                "purpose", "Post-revocation check"
                        ))))
                .andExpect(status().isBadRequest());

        assertThat(auditLogRepository.searchLogs("CREDENTIAL_REVOKED", null)).hasSize(1);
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
