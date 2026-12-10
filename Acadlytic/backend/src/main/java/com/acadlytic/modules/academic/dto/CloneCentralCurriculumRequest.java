package com.acadlytic.modules.academic.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CloneCentralCurriculumRequest(
        @NotBlank @Size(max = 64) String versionLabel,
        Long universityId,
        Boolean platformDefault
) {}
