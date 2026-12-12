package com.acadlytic.modules.students.dto;

import com.acadlytic.modules.students.entity.MentorStatus;

import java.time.Instant;

public record MentorResponse(
        Long id,
        Long collegeId,
        String staffCode,
        String fullName,
        String email,
        String phone,
        String department,
        Long linkedUserId,
        MentorStatus status,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
}
