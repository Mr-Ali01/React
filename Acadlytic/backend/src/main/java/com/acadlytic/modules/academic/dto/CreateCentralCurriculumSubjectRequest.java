package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateCentralCurriculumSubjectRequest(
        @NotNull Long centralSubjectId,
        @Size(max = 32) String officialAssignmentCode,
        @NotNull AcademicUnitType unitType,
        @NotNull CurriculumRequirementType requirementType,
        Long centralElectiveGroupId,
        @NotNull Boolean isMandatoryOfficial,
        @NotNull @DecimalMin("0.00") BigDecimal credits,
        BigDecimal maxMarks,
        BigDecimal passingMarks,
        @NotNull @Min(1) Integer displayOrder,
        @NotNull Long expectedCurriculumVersion
) {}
