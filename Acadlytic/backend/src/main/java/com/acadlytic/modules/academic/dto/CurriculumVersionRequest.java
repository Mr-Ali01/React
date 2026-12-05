package com.acadlytic.modules.academic.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CurriculumVersionRequest(
        @NotNull(message = "Expected curriculum version is required.")
        @Min(value = 0, message = "Expected curriculum version must be non-negative.")
        Long expectedCurriculumVersion
) {
}
