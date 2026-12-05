package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.CourseDegreeType;

import java.time.Instant;

public record CourseSummaryResponse(
        Long id,
        String code,
        String name,
        CourseDegreeType degreeType,
        Integer durationSemesters,
        AcademicRecordStatus status,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
}
