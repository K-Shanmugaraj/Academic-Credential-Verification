package com.acvs;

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

import com.acvs.entity.Role;
import com.acvs.repository.AcademicCredentialRepository;
import com.acvs.repository.AuditLogRepository;
import com.acvs.repository.DisclosureRequestRepository;
import com.acvs.repository.InstitutionSigningKeyRepository;
import com.acvs.repository.ShareLinkRepository;
import com.acvs.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityAndValidationTest {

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
    void sqlInjectionPayloadsAreSafelyHandledWithoutDataLeakage() throws Exception {
        String adminToken = provisionAndLoginAdmin("admin@acvs.edu", "AdminPass#2026");

        // SQLi in login email -> rejected by @Email validation (400)
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"' OR '1'='1\",\"password\":\"anything\"}"))
                .andExpect(status().isBadRequest());

        // SQLi in admin user search parameter -> parameterized JPQL returns empty list, no SQL error
        mockMvc.perform(get("/api/admin/users")
                        .param("search", "' OR 1=1 --")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // SQLi in share token resolution -> 404 Not Found
        String verifierToken = registerAndGetToken("Verifier", "v@corp.com", Role.VERIFIER);
        mockMvc.perform(get("/api/verifier/share-links/' OR '1'='1")
                        .header("Authorization", "Bearer " + verifierToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void malformedPayloadsAndInvalidEnumsReturnConsistentErrorResponses() throws Exception {
        String adminToken = provisionAndLoginAdmin("admin@acvs.edu", "AdminPass#2026");

        // Malformed JSON
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty());

        // Invalid enum query parameter
        mockMvc.perform(get("/api/admin/users")
                        .param("role", "SUPERUSER")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    private String provisionAndLoginAdmin(String email, String password) throws Exception {
        mockMvc.perform(post("/api/provisioning/admins")
                        .header("X-Provisioning-Secret", PROVISIONING_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "System Admin",
                                "email", email,
                                "password", password
                        ))))
                .andExpect(status().isCreated());

        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", password
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("accessToken").asText();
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
