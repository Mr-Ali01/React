package com.acadlytic.modules.students.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;

public record AllocateSemesterSubjectsRequest(
        @NotNull(message = "Selected elective subject IDs list is required.")
        List<Long> selectedElectiveCurriculumSubjectIds,

        Long expectedSemesterEnrollmentVersion
) {
}
