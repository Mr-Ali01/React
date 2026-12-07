package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.AcademicUnitType;

import java.time.Instant;

public record SubjectResponse(
        Long id,
        String code,
        String name,
        AcademicUnitType defaultUnitType,
        AcademicRecordStatus status,
        Long centralSubjectId,
        String officialSubjectCode,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
}
