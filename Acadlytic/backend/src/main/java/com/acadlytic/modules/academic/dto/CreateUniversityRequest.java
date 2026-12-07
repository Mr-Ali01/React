package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.UniversityType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateUniversityRequest(
        @NotBlank @Size(min = 2, max = 32)
        @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "University code must be alphanumeric with _ or -")
        String code,
        @NotBlank @Size(max = 200)
        String name,
        @Size(max = 64)
        String shortName,
        @Size(max = 200)
        String location,
        @NotNull
        UniversityType universityType
) {}
