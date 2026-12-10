package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record UpdateCurriculumSubjectRequest(
        @Positive(message = "Replacement subject ID must be positive.")
        Long replacementSubjectId,

        @Size(max = 32, message = "Assignment code must not exceed 32 characters.")
        String assignmentCode,

        @Size(max = 200, message = "Assignment name must not exceed 200 characters.")
        String assignmentName,

        @NotNull(message = "Academic unit type is required.")
        AcademicUnitType unitType,

        @NotNull(message = "Curriculum requirement type is required.")
        CurriculumRequirementType requirementType,

        @Positive(message = "Elective group ID must be positive.")
        Long electiveGroupId,

        @NotNull(message = "Credits are required.")
        @DecimalMin(value = "0.00", message = "Credits must be non-negative.")
        @DecimalMax(value = "99.99", message = "Credits must not exceed 99.99.")
        @Digits(integer = 2, fraction = 2, message = "Credits must have at most 2 integer digits and 2 decimal places.")
        BigDecimal credits,

        @DecimalMax(value = "9999.99", message = "Maximum marks must not exceed 9999.99.")
        @Digits(integer = 4, fraction = 2, message = "Maximum marks must have at most 4 integer digits and 2 decimal places.")
        BigDecimal maxMarks,

        @DecimalMin(value = "0.00", message = "Passing marks must be non-negative.")
        @DecimalMax(value = "9999.99", message = "Passing marks must not exceed 9999.99.")
        @Digits(integer = 4, fraction = 2, message = "Passing marks must have at most 4 integer digits and 2 decimal places.")
        BigDecimal passingMarks,

        @NotNull(message = "Display order is required.")
        @Min(value = 1, message = "Display order must be at least 1.")
        Integer displayOrder,

        @NotNull(message = "Expected curriculum version is required.")
        @Min(value = 0, message = "Expected curriculum version must be non-negative.")
        Long expectedCurriculumVersion,

        @NotNull(message = "Expected assignment version is required.")
        @Min(value = 0, message = "Expected assignment version must be non-negative.")
        Long expectedVersion
) {
    public UpdateCurriculumSubjectRequest(
            String assignmentCode,
            AcademicUnitType unitType,
            CurriculumRequirementType requirementType,
            Long electiveGroupId,
            BigDecimal credits,
            BigDecimal maxMarks,
            BigDecimal passingMarks,
            Integer displayOrder,
            Long expectedCurriculumVersion,
            Long expectedVersion) {
        this(null, assignmentCode, null, unitType, requirementType, electiveGroupId,
                credits, maxMarks, passingMarks, displayOrder, expectedCurriculumVersion, expectedVersion);
    }
}
