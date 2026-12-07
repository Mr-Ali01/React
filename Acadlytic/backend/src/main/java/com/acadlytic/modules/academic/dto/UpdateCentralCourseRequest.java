package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.CentralCourseOfferingScope;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateCentralCourseRequest(
        @NotBlank @Size(max = 200) String name,
        @Size(max = 200) String variantName,
        @NotNull CentralCourseOfferingScope offeringScope,
        @NotNull @Min(1) @Max(20) Integer durationSemesters,
        @NotNull Long expectedVersion
) {}
