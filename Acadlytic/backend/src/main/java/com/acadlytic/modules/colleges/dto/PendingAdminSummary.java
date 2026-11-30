package com.acadlytic.modules.colleges.dto;

import com.acadlytic.modules.auth.entity.UserStatus;

import java.time.Instant;

public record PendingAdminSummary(
        Long userId,
        String email,
        String firstName,
        String lastName,
        UserStatus status,
        boolean emailVerified,
        Instant invitationExpiresAt
) {}
