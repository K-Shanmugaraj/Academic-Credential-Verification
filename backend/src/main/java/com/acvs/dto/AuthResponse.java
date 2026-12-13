package com.acvs.dto;

/**
 * Authentication response containing the signed JWT access token and sanitized user info.
 */
public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresInMs,
        UserResponse user
) {
}
