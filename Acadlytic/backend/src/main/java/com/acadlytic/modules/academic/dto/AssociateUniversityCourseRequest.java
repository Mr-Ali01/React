package com.acadlytic.modules.academic.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AssociateUniversityCourseRequest(
        @NotNull Long centralCourseId,
        @Size(max = 32) String sourceCourseCode,
        Long defaultCentralCurriculumId
) {}
