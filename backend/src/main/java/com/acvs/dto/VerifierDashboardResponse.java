package com.acvs.dto;

import java.util.List;

/**
 * Verifier dashboard payload containing profile, request counts, and disclosure history.
 */
public record VerifierDashboardResponse(
        UserResponse verifier,
        long totalRequests,
        long pendingRequests,
        long approvedRequests,
        long rejectedRequests,
        long expiredRequests,
        List<DisclosureRequestResponse> requests
) {
}
