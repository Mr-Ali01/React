package com.acadlytic.modules.students.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PromoteSemesterRequest(
        @NotNull(message = "Target academic year is required.")
        Long targetAcademicYearId,

        @NotNull(message = "Expected current semester number is required.")
        @Min(value = 1, message = "Expected current semester must be at least 1.")
        Integer expectedCurrentSemester,

        @NotNull(message = "Expected enrollment version is required.")
        Long expectedEnrollmentVersion,

        List<Long> selectedElectiveCurriculumSubjectIds,

        @Size(max = 500, message = "Remarks must be at most 500 characters.")
        String remarks
) {
}
