package com.acvs.dto;

import com.acvs.entity.AccountStatus;

import jakarta.validation.constraints.NotNull;

/**
 * Request payload for activating or deactivating an existing user account.
 */
public record UserStatusUpdateRequest(
        @NotNull(message = "Account status is required")
        AccountStatus status
) {
}
