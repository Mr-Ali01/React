package com.acadlytic.modules.academic.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record UpdateElectiveGroupRequest(
        @NotBlank(message = "Elective group code is required.")
        @Size(max = 32, message = "Elective group code must not exceed 32 characters.")
        String code,

        @NotBlank(message = "Elective group name is required.")
        @Size(max = 120, message = "Elective group name must not exceed 120 characters.")
        String name,

        @NotNull(message = "Minimum selection count is required.")
        @Min(value = 1, message = "Minimum selection count must be at least 1.")
        Integer minSelectCount,

        @NotNull(message = "Maximum selection count is required.")
        @Min(value = 1, message = "Maximum selection count must be at least 1.")
        Integer maxSelectCount,

        @NotNull(message = "Required credits is required.")
        @DecimalMin(value = "0.00", message = "Required credits must be non-negative.")
        @DecimalMax(value = "999.99", message = "Required credits must not exceed 999.99.")
        @Digits(integer = 3, fraction = 2, message = "Required credits must have at most 3 integer digits and 2 decimal places.")
        BigDecimal requiredCredits,

        @NotNull(message = "Expected curriculum version is required.")
        @Min(value = 0, message = "Expected curriculum version must be non-negative.")
        Long expectedCurriculumVersion,

        @NotNull(message = "Expected elective group version is required.")
        @Min(value = 0, message = "Expected elective group version must be non-negative.")
        Long expectedVersion
) {
}
