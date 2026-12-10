package com.acadlytic.modules.academic.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateCentralSemesterRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull Long expectedCurriculumVersion
) {}
