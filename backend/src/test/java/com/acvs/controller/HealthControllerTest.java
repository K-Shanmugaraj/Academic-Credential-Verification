package com.acvs.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.acvs.config.CorsConfig;
import com.acvs.config.SecurityConfig;
import com.acvs.security.CustomUserDetailsService;
import com.acvs.security.JwtAuthenticationFilter;
import com.acvs.security.JwtService;
import com.acvs.security.RestAccessDeniedHandler;
import com.acvs.security.RestAuthenticationEntryPoint;
import com.acvs.service.HealthService;

@WebMvcTest(HealthController.class)
@Import({
        SecurityConfig.class,
        CorsConfig.class,
        HealthService.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class
})
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService userDetailsService;

    @Test
    void healthEndpointReturnsUpStatusWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/health").header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("academic-credential-verification"))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.javaVersion").isNotEmpty())
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }
}
