package com.acadlytic.modules.academic.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdoptTemplateRequest(
        @NotNull Long centralCurriculumId,
        @Size(max = 64) String versionLabel
) {}
