package com.acadlytic.modules.students.dto;

import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;
import com.acadlytic.modules.students.entity.SubjectAllocationSource;
import com.acadlytic.modules.students.entity.SubjectAllocationStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record StudentSubjectAllocationResponse(
        Long id,
        Long curriculumSubjectId,
        String subjectCode,
        String subjectName,
        AcademicUnitType unitType,
        CurriculumRequirementType requirementType,
        BigDecimal credits,
        BigDecimal maxMarks,
        BigDecimal passingMarks,
        SubjectAllocationSource allocationSource,
        SubjectAllocationStatus status,
        Instant createdAt
) {
}
