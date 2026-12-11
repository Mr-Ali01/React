package com.acadlytic.modules.students.dto;

import jakarta.validation.constraints.NotNull;

public record AcademicYearVersionRequest(
        @NotNull(message = "Expected version is required.")
        Long expectedVersion
) {
}
