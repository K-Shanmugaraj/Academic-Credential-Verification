package com.acvs.dto;

import java.time.Instant;

/**
 * Response payload returned by the backend health-check endpoint.
 */
public record HealthResponse(
        String status,
        String service,
        String message,
        String javaVersion,
        Instant timestamp
) {
}
