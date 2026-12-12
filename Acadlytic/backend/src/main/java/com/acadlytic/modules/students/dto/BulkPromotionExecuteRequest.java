package com.acadlytic.modules.students.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record BulkPromotionExecuteRequest(
        @NotNull(message = "Course is required.")
        Long courseId,

        @NotNull(message = "Batch is required.")
        Long batchId,

        @NotNull(message = "Source semester number is required.")
        @Min(value = 1, message = "Source semester must be at least 1.")
        Integer fromSemesterNumber,

        @NotNull(message = "Target academic year is required.")
        Long targetAcademicYearId,

        @NotEmpty(message = "At least one student enrollment must be selected.")
        @Valid
        List<Item> items,

        List<Long> selectedElectiveCurriculumSubjectIds,

        @Size(max = 500, message = "Remarks must be at most 500 characters.")
        String remarks
) {
    public record Item(
            @NotNull(message = "Enrollment ID is required.")
            Long enrollmentId,

            @NotNull(message = "Expected enrollment version is required.")
            Long expectedEnrollmentVersion
    ) {
    }
}
