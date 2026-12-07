package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.UniversityType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateUniversityRequest(
        @NotBlank @Size(max = 200)
        String name,
        @Size(max = 64)
        String shortName,
        @Size(max = 200)
        String location,
        @NotNull
        UniversityType universityType,
        @NotNull
        Long expectedVersion
) {}
