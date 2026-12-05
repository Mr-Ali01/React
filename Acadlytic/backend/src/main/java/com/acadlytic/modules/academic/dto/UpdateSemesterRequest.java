package com.acadlytic.modules.academic.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateSemesterRequest(
        @NotNull(message = "Semester number is required.")
        @Min(value = 1, message = "Semester number must be at least 1.")
        Integer semesterNumber,

        @NotBlank(message = "Semester name is required.")
        @Size(max = 100, message = "Semester name must not exceed 100 characters.")
        String name,

        @NotNull(message = "Expected curriculum version is required.")
        @Min(value = 0, message = "Expected curriculum version must be non-negative.")
        Long expectedCurriculumVersion,

        @NotNull(message = "Expected semester version is required.")
        @Min(value = 0, message = "Expected semester version must be non-negative.")
        Long expectedVersion
) {
}
