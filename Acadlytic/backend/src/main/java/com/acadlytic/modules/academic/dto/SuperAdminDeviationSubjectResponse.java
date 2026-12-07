package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;

import java.math.BigDecimal;

public record SuperAdminDeviationSubjectResponse(
        Long curriculumSubjectId,
        Long semesterId,
        Integer semesterNumber,
        String semesterName,
        String assignmentCode,
        String effectiveCode,
        String officialSubjectCode,
        String officialSubjectName,
        String localSubjectName,
        AcademicUnitType unitType,
        CurriculumRequirementType requirementType,
        BigDecimal officialCredits,
        BigDecimal credits,
        BigDecimal officialMaxMarks,
        BigDecimal maxMarks,
        BigDecimal officialPassingMarks,
        BigDecimal passingMarks,
        boolean isMandatoryOfficial
) {}
