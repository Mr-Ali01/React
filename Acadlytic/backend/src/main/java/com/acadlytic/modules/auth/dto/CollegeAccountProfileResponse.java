package com.acadlytic.modules.auth.dto;

import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.entity.UserStatus;

import java.time.Instant;

public record CollegeAccountProfileResponse(
        Long id,
        String email,
        String firstName,
        String lastName,
        String contactPhone,
        Role role,
        UserStatus status,
        boolean emailVerified,
        Long collegeId,
        String collegeName,
        String collegeCode,
        Instant createdAt,
        Instant updatedAt
) {}
