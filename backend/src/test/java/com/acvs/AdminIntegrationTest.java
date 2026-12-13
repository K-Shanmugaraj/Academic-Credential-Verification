package com.acvs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.acvs.config.AdminBootstrapInitializer;
import com.acvs.entity.Role;
import com.acvs.repository.AuditLogRepository;
import com.acvs.repository.UserRepository;
import com.acvs.service.AuditLogService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminIntegrationTest {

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
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AuditLogService auditLogService;

    @BeforeEach
    void cleanDatabase() {
        auditLogRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void publicRegistrationRejectsAdminRole() throws Exception {
        String payload = objectMapper.writeValueAsString(Map.of(
                "fullName", "Rogue Admin",
                "email", "rogue-admin@acvs.edu",
                "password", "StrongPass#2026",
                "role", "ADMIN"
        ));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());

        assertThat(userRepository.existsByEmailIgnoreCase("rogue-admin@acvs.edu")).isFalse();
    }

    @Test
    void controlledAdminProvisioningAndBootstrapRespectSecurityGuards() throws Exception {
        String requestPayload = objectMapper.writeValueAsString(Map.of(
                "fullName", "Initial Admin",
                "email", "admin@acvs.edu",
                "password", "AdminSecret#2026"
        ));

        // Missing or invalid provisioning secret is denied
        mockMvc.perform(post("/api/provisioning/admins")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestPayload))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/provisioning/admins")
                        .header("X-Provisioning-Secret", "invalid-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestPayload))
                .andExpect(status().isForbidden());

        // Valid provisioning secret provisions ROLE_ADMIN
        mockMvc.perform(post("/api/provisioning/admins")
                        .header("X-Provisioning-Secret", PROVISIONING_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        // Bootstrap runner skips when an ADMIN already exists
        AdminBootstrapInitializer initializer = new AdminBootstrapInitializer(
                userRepository,
                passwordEncoder,
                auditLogService,
                "second-admin@acvs.edu",
                "AnotherAdmin#2026",
                "Second Admin"
        );
        initializer.run(new DefaultApplicationArguments());
        assertThat(userRepository.existsByEmailIgnoreCase("second-admin@acvs.edu")).isFalse();
    }

    @Test
    void nonAdminRolesCannotAccessAnyAdminEndpoint() throws Exception {
        String studentToken = registerAndGetToken("student@acvs.edu", Role.STUDENT);
        String verifierToken = registerAndGetToken("verifier@acvs.edu", Role.VERIFIER);
        Long pendingId = submitInstitutionApplication("Pending Uni", "pending@uni.edu");

        // Unauthenticated requests return 401
        mockMvc.perform(get("/api/admin/dashboard")).andExpect(status().isUnauthorized());

        // Student and Verifier tokens receive 403 across every admin endpoint
        for (String token : new String[]{studentToken, verifierToken}) {
            mockMvc.perform(get("/api/admin/dashboard").header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/admin/institutions").header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/admin/institutions/" + pendingId + "/approve")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/admin/institutions/" + pendingId + "/reject")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(patch("/api/admin/users/" + pendingId + "/status")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"SUSPENDED\"}"))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/admin/audit-logs").header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }

        // Approved institution also receives 403 on admin endpoints
        mockMvc.perform(post("/api/provisioning/institutions/" + pendingId + "/approve")
                        .header("X-Provisioning-Secret", PROVISIONING_SECRET))
                .andExpect(status().isOk());
        String institutionToken = loginAndGetToken("pending@uni.edu", "InstitutionPass#2026");

        mockMvc.perform(get("/api/admin/dashboard").header("Authorization", "Bearer " + institutionToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminDashboardMetricsInstitutionApprovalsRejectionsAndAuditLogsWorkEndToEnd() throws Exception {
        String adminToken = provisionAndLoginAdmin("admin@acvs.edu", "AdminPass#2026");

        registerAndGetToken("s1@acvs.edu", Role.STUDENT);
        registerAndGetToken("s2@acvs.edu", Role.STUDENT);
        registerAndGetToken("v1@acvs.edu", Role.VERIFIER);

        Long inst1 = submitInstitutionApplication("Alpha University", "alpha@uni.edu");
        Long inst2 = submitInstitutionApplication("Beta College", "beta@college.edu");
        submitInstitutionApplication("Gamma Institute", "gamma@inst.edu");

        // Approve Alpha University
        mockMvc.perform(post("/api/admin/institutions/" + inst1 + "/approve")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.trustedIssuer").value(true))
                .andExpect(jsonPath("$.reviewedBy").value("admin@acvs.edu"))
                .andExpect(jsonPath("$.reviewedAt").isNotEmpty());

        // Reject Beta College with reason
        mockMvc.perform(post("/api/admin/institutions/" + inst2 + "/reject")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Unverified accreditation domain\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.trustedIssuer").value(false))
                .andExpect(jsonPath("$.rejectionReason").value("Unverified accreditation domain"))
                .andExpect(jsonPath("$.reviewedBy").value("admin@acvs.edu"));

        // Rejected institution cannot log in
        String rejectedLoginPayload = objectMapper.writeValueAsString(Map.of(
                "email", "beta@college.edu",
                "password", "InstitutionPass#2026"
        ));
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rejectedLoginPayload))
                .andExpect(status().isForbidden());

        // Dashboard returns exact live counts and recent activities
        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalStudents").value(2))
                .andExpect(jsonPath("$.totalVerifiers").value(1))
                .andExpect(jsonPath("$.totalInstitutions").value(3))
                .andExpect(jsonPath("$.pendingInstitutions").value(1))
                .andExpect(jsonPath("$.approvedInstitutions").value(1))
                .andExpect(jsonPath("$.rejectedInstitutions").value(1))
                .andExpect(jsonPath("$.recentActivities.length()").value(3));

        // Institution search and status filter
        mockMvc.perform(get("/api/admin/institutions")
                        .param("status", "PENDING_APPROVAL")
                        .param("search", "Gamma")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].email").value("gamma@inst.edu"));

        // Audit logs reflect approval and rejection
        mockMvc.perform(get("/api/admin/audit-logs")
                        .param("action", "INSTITUTION_REJECTED")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].actorEmail").value("admin@acvs.edu"))
                .andExpect(jsonPath("$[0].targetEmail").value("beta@college.edu"));
    }

    @Test
    void adminUserModerationActivatesDeactivatesAndEnforcesAccessSuspension() throws Exception {
        String adminToken = provisionAndLoginAdmin("admin@acvs.edu", "AdminPass#2026");
        Long adminId = userRepository.findByEmailIgnoreCase("admin@acvs.edu").orElseThrow().getId();

        String studentToken = registerAndGetToken("student-mod@acvs.edu", Role.STUDENT);
        Long studentId = userRepository.findByEmailIgnoreCase("student-mod@acvs.edu").orElseThrow().getId();

        // Admin cannot deactivate self
        mockMvc.perform(patch("/api/admin/users/" + adminId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SUSPENDED\"}"))
                .andExpect(status().isBadRequest());

        // Deactivate student
        mockMvc.perform(patch("/api/admin/users/" + studentId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SUSPENDED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));

        // Suspended student's existing JWT and new logins are both rejected
        mockMvc.perform(get("/api/student/dashboard")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"student-mod@acvs.edu\",\"password\":\"RolePassword#2026\"}"))
                .andExpect(status().isForbidden());

        // Reactivate student
        mockMvc.perform(patch("/api/admin/users/" + studentId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"student-mod@acvs.edu\",\"password\":\"RolePassword#2026\"}"))
                .andExpect(status().isOk());

        // User search & filter
        mockMvc.perform(get("/api/admin/users")
                        .param("role", "STUDENT")
                        .param("search", "student-mod")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("ACTIVE"));
    }

    private String provisionAndLoginAdmin(String email, String password) throws Exception {
        String payload = objectMapper.writeValueAsString(Map.of(
                "fullName", "System Admin",
                "email", email,
                "password", password
        ));
        mockMvc.perform(post("/api/provisioning/admins")
                        .header("X-Provisioning-Secret", PROVISIONING_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated());
        return loginAndGetToken(email, password);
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

    private Long submitInstitutionApplication(String organizationName, String email) throws Exception {
        String payload = objectMapper.writeValueAsString(Map.of(
                "fullName", "Registrar Contact",
                "email", email,
                "password", "InstitutionPass#2026",
                "organizationName", organizationName
        ));
        MvcResult result = mockMvc.perform(post("/api/auth/institution-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isAccepted())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.get("user").get("id").asLong();
    }

    private String loginAndGetToken(String email, String password) throws Exception {
        String payload = objectMapper.writeValueAsString(Map.of(
                "email", email,
                "password", password
        ));
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("accessToken").asText();
    }
}
