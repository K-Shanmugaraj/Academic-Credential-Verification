package com.acvs.service;

import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.acvs.dto.HealthResponse;

/**
 * Provides runtime service health metadata for status verification.
 */
@Service
public class HealthService {

    @Value("${spring.application.name:academic-credential-verification}")
    private String applicationName;

    public HealthResponse getHealthStatus() {
        return new HealthResponse(
                "UP",
                applicationName,
                "Academic Credential Verification backend is running",
                System.getProperty("java.version"),
                Instant.now()
        );
    }
}
