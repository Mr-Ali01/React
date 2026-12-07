package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.AcademicUnitType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateCentralSubjectRequest(
        @NotNull Long universityId,
        @NotBlank @Size(min = 2, max = 32)
        @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "Official code must be alphanumeric with _ or -")
        String officialCode,
        @NotBlank @Size(max = 200) String officialName,
        @NotBlank @Size(max = 64) String contextKey,
        @NotNull AcademicUnitType defaultUnitType
) {}
