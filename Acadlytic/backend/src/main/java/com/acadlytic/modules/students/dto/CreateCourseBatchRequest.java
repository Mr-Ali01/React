package com.acadlytic.modules.students.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateCourseBatchRequest(
        @NotNull(message = "Course is required.")
        Long courseId,

        @NotNull(message = "Published curriculum is required.")
        Long curriculumId,

        @NotNull(message = "Academic year is required.")
        Long academicYearId,

        @NotBlank(message = "Batch code is required.")
        @Size(max = 32, message = "Batch code must be at most 32 characters.")
        String code,

        @NotBlank(message = "Batch name is required.")
        @Size(max = 150, message = "Batch name must be at most 150 characters.")
        String name,

        @Min(value = 1, message = "Intake capacity must be at least 1.")
        int intakeCapacity,

        boolean sectionRequired
) {
}
