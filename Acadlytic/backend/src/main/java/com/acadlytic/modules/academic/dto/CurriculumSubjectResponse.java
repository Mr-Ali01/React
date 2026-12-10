package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;
import com.acadlytic.modules.academic.entity.CustomizationOrigin;

import java.math.BigDecimal;
import java.time.Instant;

public record CurriculumSubjectResponse(
        Long id,
        Long semesterId,
        Long subjectId,
        Long electiveGroupId,
        String assignmentCode,
        String assignmentName,
        String snapshotSubjectCode,
        String snapshotSubjectName,
        String effectiveCode,
        String effectiveName,
        AcademicUnitType unitType,
        CurriculumRequirementType requirementType,
        BigDecimal credits,
        BigDecimal maxMarks,
        BigDecimal passingMarks,
        Integer displayOrder,
        Long sourceCentralCsId,
        Long centralSubjectId,
        String officialSubjectCode,
        String officialSubjectName,
        BigDecimal officialCredits,
        BigDecimal officialMaxMarks,
        BigDecimal officialPassingMarks,
        boolean isMandatoryOfficial,
        CustomizationOrigin customizationOrigin,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
}
