package com.acadlytic.modules.academic.dto;

import jakarta.validation.constraints.NotNull;

public record AdoptCourseRequest(
        @NotNull Long centralCourseId,
        @NotNull Long centralCurriculumId
) {}
