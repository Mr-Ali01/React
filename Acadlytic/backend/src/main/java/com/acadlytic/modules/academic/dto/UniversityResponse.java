package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.UniversityType;

import java.time.Instant;

public record UniversityResponse(
        Long id,
        String code,
        String name,
        String shortName,
        String location,
        UniversityType universityType,
        AcademicRecordStatus status,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {}
