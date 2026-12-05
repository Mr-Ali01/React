package com.acadlytic.modules.academic.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateCurriculumRequest(
        @NotBlank(message = "Version label is required.")
        @Size(max = 64, message = "Version label must not exceed 64 characters.")
        String versionLabel,

        @NotNull(message = "Duration in semesters is required.")
        @Min(value = 1, message = "Duration must be at least 1 semester.")
        @Max(value = 20, message = "Duration must not exceed 20 semesters.")
        Integer durationSemesters,

        @NotNull(message = "Expected curriculum version is required.")
        @Min(value = 0, message = "Expected curriculum version must be non-negative.")
        Long expectedCurriculumVersion
) {
}
