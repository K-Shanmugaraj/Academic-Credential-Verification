package com.acvs.dto;

import java.time.Instant;

/**
 * Standard error response returned by the global exception handler.
 */
public record ErrorResponse(
        int status,
        String error,
        String message,
        Instant timestamp
) {
}
