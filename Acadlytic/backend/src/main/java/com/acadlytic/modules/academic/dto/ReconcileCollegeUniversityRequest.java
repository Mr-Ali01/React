package com.acadlytic.modules.academic.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReconcileCollegeUniversityRequest(
        @NotNull
        Long universityId,
        @NotBlank @Size(max = 255)
        String reason,
        @NotNull
        Long expectedVersion
) {}
