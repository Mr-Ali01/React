package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.AcademicUnitType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateSubjectRequest(
        @NotBlank(message = "Subject code is required.")
        @Size(max = 32, message = "Subject code must not exceed 32 characters.")
        String code,

        @NotBlank(message = "Subject name is required.")
        @Size(max = 200, message = "Subject name must not exceed 200 characters.")
        String name,

        @NotNull(message = "Default unit type is required.")
        AcademicUnitType defaultUnitType,

        @NotNull(message = "Expected version is required.")
        @Min(value = 0, message = "Expected version must be non-negative.")
        Long expectedVersion
) {
}
