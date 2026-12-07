package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.AcademicUnitType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateCentralSubjectRequest(
        @NotBlank @Size(max = 200) String officialName,
        @NotNull AcademicUnitType defaultUnitType,
        @NotNull Long expectedVersion
) {}
