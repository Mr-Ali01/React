package com.acadlytic.modules.colleges.dto;

import com.acadlytic.modules.auth.entity.UserStatus;
import com.acadlytic.modules.colleges.entity.CollegeStatus;

import java.time.Instant;

/**
 * Response DTO for Super Admin assigning or replacing a college's primary COLLEGE_ADMIN
 * (Phase 04, Module 4.4). Never exposes raw invitation tokens.
 */
public record AssignCollegeAdminResponse(
        Long collegeId,
        String collegeCode,
        CollegeStatus collegeStatus,
        Long collegeVersion,
        OutgoingAdminSummary outgoingAdmin,
        PendingAdminSummary pendingAdmin,
        int sessionsRevokedCount
) {
    public record OutgoingAdminSummary(
            Long userId,
            String email,
            UserStatus status
    ) {
    }

    public record PendingAdminSummary(
            Long userId,
            String email,
            String firstName,
            String lastName,
            UserStatus status,
            boolean emailVerified,
            Instant invitationExpiresAt
    ) {
    }
}
