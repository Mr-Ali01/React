package com.acadlytic.modules.academic.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record MatchCentralSubjectRequest(
        @NotNull(message = "Central subject ID is required.")
        @Positive(message = "Central subject ID must be positive.")
        Long centralSubjectId,

        @Size(max = 500, message = "Decision note must not exceed 500 characters.")
        String decisionNote,

        @NotNull(message = "Expected version is required.")
        @Min(value = 0, message = "Expected version must be non-negative.")
        Long expectedVersion
) {
}
