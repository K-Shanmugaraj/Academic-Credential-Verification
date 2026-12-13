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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.acvs.entity.Role;
import com.acvs.entity.User;
import com.acvs.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void cleanDatabase() {
        userRepository.deleteAll();
    }

    @Test
    void healthEndpointRemainsPubliclyAccessible() throws Exception {
        mockMvc.perform(get("/api/health").header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void studentRegistrationHashesPasswordOmitsHashAndAuthenticates() throws Exception {
        String rawPassword = "StudentPassword#2026";
        String payload = objectMapper.writeValueAsString(Map.of(
                "fullName", "Aarav Patel",
                "email", "Aarav@University.edu",
                "password", rawPassword,
                "role", "STUDENT"
        ));

        MvcResult registerResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.email").value("aarav@university.edu"))
                .andExpect(jsonPath("$.user.role").value("STUDENT"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andReturn();

        User persisted = userRepository.findByEmailIgnoreCase("aarav@university.edu").orElseThrow();
        assertThat(persisted.getPasswordHash()).isNotEqualTo(rawPassword);
        assertThat(passwordEncoder.matches(rawPassword, persisted.getPasswordHash())).isTrue();

        JsonNode body = objectMapper.readTree(registerResult.getResponse().getContentAsString());
        String token = body.get("accessToken").asText();

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("aarav@university.edu"))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void duplicateEmailRegistrationReturnsConflict() throws Exception {
        String payload = objectMapper.writeValueAsString(Map.of(
                "fullName", "Priya Sharma",
                "email", "priya@verifier.org",
                "password", "VerifierPass#2026",
                "role", "VERIFIER"
        ));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated());

        String duplicatePayload = objectMapper.writeValueAsString(Map.of(
                "fullName", "Priya Duplicate",
                "email", "PRIYA@VERIFIER.ORG",
                "password", "AnotherPass#2026",
                "role", "STUDENT"
        ));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicatePayload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void selfRegistrationAsInstitutionIsBlocked() throws Exception {
        String payload = objectMapper.writeValueAsString(Map.of(
                "fullName", "Unauthorized Registrar",
                "email", "rogue@institution.edu",
                "password", "StrongPass#2026",
                "role", "INSTITUTION",
                "organizationName", "Rogue University"
        ));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        assertThat(userRepository.existsByEmailIgnoreCase("rogue@institution.edu")).isFalse();
    }

    @Test
    void loginRejectsInvalidCredentialsAndInvalidJwtIsRejected() throws Exception {
        String registerPayload = objectMapper.writeValueAsString(Map.of(
                "fullName", "Student One",
                "email", "student1@college.edu",
                "password", "ValidPass#2026",
                "role", "STUDENT"
        ));
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerPayload))
                .andExpect(status().isCreated());

        String badLoginPayload = objectMapper.writeValueAsString(Map.of(
                "email", "student1@college.edu",
                "password", "WrongPassword!"
        ));
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badLoginPayload))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid JWT access token"));
    }

    @Test
    void institutionOnboardingRequiresControlledApprovalAndEnforcesRoleBoundaries() throws Exception {
        String applicationPayload = objectMapper.writeValueAsString(Map.of(
                "fullName", "Dean Office",
                "email", "registrar@nit.edu",
                "password", "InstitutionPass#2026",
                "organizationName", "National Institute of Technology"
        ));

        MvcResult applicationResult = mockMvc.perform(post("/api/auth/institution-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(applicationPayload))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.user.role").value("INSTITUTION"))
                .andExpect(jsonPath("$.user.status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$.user.trustedIssuer").value(false))
                .andReturn();

        Long institutionId = objectMapper
                .readTree(applicationResult.getResponse().getContentAsString())
                .get("user").get("id").asLong();

        // Pending institution cannot log in yet
        String loginPayload = objectMapper.writeValueAsString(Map.of(
                "email", "registrar@nit.edu",
                "password", "InstitutionPass#2026"
        ));
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginPayload))
                .andExpect(status().isForbidden());

        // Wrong provisioning secret is rejected
        mockMvc.perform(post("/api/provisioning/institutions/" + institutionId + "/approve")
                        .header("X-Provisioning-Secret", "wrong-secret"))
                .andExpect(status().isForbidden());

        // Valid provisioning secret approves institution
        mockMvc.perform(post("/api/provisioning/institutions/" + institutionId + "/approve")
                        .header("X-Provisioning-Secret", "test-provisioning-secret-value"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.trustedIssuer").value(true));

        // Approved institution can log in and access institution dashboard, but not student/verifier
        MvcResult institutionLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginPayload))
                .andExpect(status().isOk())
                .andReturn();
        String institutionToken = objectMapper
                .readTree(institutionLogin.getResponse().getContentAsString())
                .get("accessToken").asText();

        mockMvc.perform(get("/api/institution/dashboard")
                        .header("Authorization", "Bearer " + institutionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.institution.role").value("INSTITUTION"))
                .andExpect(jsonPath("$.institution.trustedIssuer").value(true))
                .andExpect(jsonPath("$.signingKey.algorithm").value("Ed25519"));

        mockMvc.perform(get("/api/student/dashboard")
                        .header("Authorization", "Bearer " + institutionToken))
                .andExpect(status().isForbidden());

        // Student cannot access institution or verifier endpoints
        String studentToken = registerAndGetToken("student@acvs.edu", Role.STUDENT);
        mockMvc.perform(get("/api/student/dashboard")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.student.role").value("STUDENT"));

        mockMvc.perform(get("/api/institution/dashboard")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/verifier/dashboard")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        // Verifier cannot access student or institution endpoints
        String verifierToken = registerAndGetToken("verifier@acvs.edu", Role.VERIFIER);
        mockMvc.perform(get("/api/verifier/dashboard")
                        .header("Authorization", "Bearer " + verifierToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verifier.role").value("VERIFIER"));

        mockMvc.perform(get("/api/student/dashboard")
                        .header("Authorization", "Bearer " + verifierToken))
                .andExpect(status().isForbidden());
    }

    private String registerAndGetToken(String email, Role role) throws Exception {
        String payload = objectMapper.writeValueAsString(Map.of(
                "fullName", "Test " + role.name(),
                "email", email,
                "password", "RolePassword#2026",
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
