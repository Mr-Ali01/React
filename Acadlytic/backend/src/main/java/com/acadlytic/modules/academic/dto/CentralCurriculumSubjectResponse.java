package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;

import java.math.BigDecimal;

public record CentralCurriculumSubjectResponse(
        Long id,
        Long centralSubjectId,
        String officialAssignmentCode,
        String officialSubjectCode,
        String officialSubjectName,
        String effectiveCode,
        AcademicUnitType unitType,
        CurriculumRequirementType requirementType,
        boolean isMandatoryOfficial,
        BigDecimal credits,
        BigDecimal maxMarks,
        BigDecimal passingMarks,
        Integer displayOrder
) {}
