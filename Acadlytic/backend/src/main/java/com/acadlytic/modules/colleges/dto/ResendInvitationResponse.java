package com.acadlytic.modules.colleges.dto;

import java.time.Instant;

/**
 * Response DTO for resending an invitation to the current pending COLLEGE_ADMIN invitee
 * (Phase 04, Module 4.4). Never exposes raw invitation tokens.
 */
public record ResendInvitationResponse(
        Long collegeId,
        Long pendingAdminUserId,
        String email,
        Instant invitationExpiresAt
) {
}
