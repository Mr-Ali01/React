package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.CourseDegreeType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateCourseRequest(
        @NotBlank(message = "Course code is required.")
        @Size(max = 32, message = "Course code must not exceed 32 characters.")
        String code,

        @NotBlank(message = "Course name is required.")
        @Size(max = 200, message = "Course name must not exceed 200 characters.")
        String name,

        @NotNull(message = "Degree type is required.")
        CourseDegreeType degreeType,

        @NotNull(message = "Duration in semesters is required.")
        @Min(value = 1, message = "Duration must be at least 1 semester.")
        @Max(value = 20, message = "Duration must not exceed 20 semesters.")
        Integer durationSemesters,

        @NotNull(message = "Expected version is required.")
        @Min(value = 0, message = "Expected version must be non-negative.")
        Long expectedVersion
) {
}
