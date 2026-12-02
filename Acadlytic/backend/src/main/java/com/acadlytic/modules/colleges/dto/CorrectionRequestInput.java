package com.acadlytic.modules.colleges.dto;

import com.acadlytic.modules.colleges.entity.CorrectionTargetType;
import com.acadlytic.modules.colleges.entity.DocumentCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CorrectionRequestInput(
        @NotNull(message = "Correction target type is required.")
        CorrectionTargetType targetType,

        DocumentCategory targetDocumentCategory,

        Long targetDocumentId,

        @Size(max = 80, message = "Target section or field must not exceed 80 characters.")
        String targetSectionOrField,

        @NotBlank(message = "Correction reason is required.")
        @Size(max = 500, message = "Correction reason must not exceed 500 characters.")
        String reason,

        @NotBlank(message = "Correction instructions are required.")
        @Size(max = 1000, message = "Correction instructions must not exceed 1000 characters.")
        String instructions,

        Boolean clarificationAllowed
) {}
