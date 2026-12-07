package com.acadlytic.modules.academic.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateCentralElectiveGroupRequest(
        @NotBlank @Size(min = 1, max = 32)
        @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "Group code must be alphanumeric with _ or -")
        String code,
        @NotBlank @Size(max = 120) String name,
        @NotNull @Min(1) Integer minSelectCount,
        @NotNull @Min(1) Integer maxSelectCount,
        @NotNull @DecimalMin("0.00") BigDecimal requiredCredits,
        @NotNull Long expectedCurriculumVersion
) {}
