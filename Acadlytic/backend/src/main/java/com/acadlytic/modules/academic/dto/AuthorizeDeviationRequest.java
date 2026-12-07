package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.DeviationTargetField;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AuthorizeDeviationRequest(
        Long curriculumSubjectId,
        @NotNull DeviationTargetField targetField,
        @NotBlank @Size(max = 100) String authorizedValue,
        @NotBlank @Size(max = 500) String reason,
        @NotBlank @Size(max = 255) String provenanceRef
) {}
