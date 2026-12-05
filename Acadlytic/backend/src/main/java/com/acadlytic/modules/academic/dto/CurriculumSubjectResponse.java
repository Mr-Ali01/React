package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;

import java.math.BigDecimal;
import java.time.Instant;

public record CurriculumSubjectResponse(
        Long id,
        Long semesterId,
        Long subjectId,
        Long electiveGroupId,
        String assignmentCode,
        String snapshotSubjectCode,
        String snapshotSubjectName,
        String effectiveCode,
        AcademicUnitType unitType,
        CurriculumRequirementType requirementType,
        BigDecimal credits,
        BigDecimal maxMarks,
        BigDecimal passingMarks,
        Integer displayOrder,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
}
