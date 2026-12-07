package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.CentralCourseOfferingScope;
import com.acadlytic.modules.academic.entity.CourseDegreeType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateCentralCourseRequest(
        @NotNull Long universityId,
        @NotBlank @Size(min = 2, max = 32)
        @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "Course code must be alphanumeric with _ or -")
        String code,
        @NotBlank @Size(max = 200) String name,
        @NotNull CourseDegreeType degreeType,
        @NotBlank @Size(max = 64) String courseFamily,
        @Size(max = 200) String variantName,
        @NotNull CentralCourseOfferingScope offeringScope,
        @NotNull @Min(1) @Max(20) Integer durationSemesters
) {}
