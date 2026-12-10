package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.AcademicUnitType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ApproveCentralSubjectRequest(
        @Size(max = 32, message = "Official code must not exceed 32 characters.")
        String officialCode,

        @Size(max = 200, message = "Official name must not exceed 200 characters.")
        String officialName,

        @Size(max = 64, message = "Context key must not exceed 64 characters.")
        String contextKey,

        AcademicUnitType defaultUnitType,

        @Size(max = 500, message = "Decision note must not exceed 500 characters.")
        String decisionNote,

        @NotNull(message = "Expected version is required.")
        @Min(value = 0, message = "Expected version must be non-negative.")
        Long expectedVersion
) {
}
