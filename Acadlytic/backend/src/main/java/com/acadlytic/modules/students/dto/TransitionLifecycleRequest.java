package com.acadlytic.modules.students.dto;

import com.acadlytic.modules.students.entity.StudentLifecycleStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record TransitionLifecycleRequest(
        @NotNull(message = "Target lifecycle status is required.")
        StudentLifecycleStatus targetStatus,

        @Size(max = 500, message = "Reason must be at most 500 characters.")
        String reason,

        LocalDate effectiveDate,

        List<Long> selectedElectiveCurriculumSubjectIds,

        @NotNull(message = "Expected enrollment version is required.")
        Long expectedEnrollmentVersion
) {
}
