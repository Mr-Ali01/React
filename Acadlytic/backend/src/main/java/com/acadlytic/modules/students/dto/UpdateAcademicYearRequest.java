package com.acadlytic.modules.students.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UpdateAcademicYearRequest(
        @NotBlank(message = "Academic year code is required.")
        @Size(max = 32, message = "Academic year code must be at most 32 characters.")
        String code,

        @NotBlank(message = "Academic year name is required.")
        @Size(max = 150, message = "Academic year name must be at most 150 characters.")
        String name,

        @NotNull(message = "Start date is required.")
        LocalDate startDate,

        @NotNull(message = "End date is required.")
        LocalDate endDate,

        @NotNull(message = "Expected version is required.")
        Long expectedVersion
) {
}
