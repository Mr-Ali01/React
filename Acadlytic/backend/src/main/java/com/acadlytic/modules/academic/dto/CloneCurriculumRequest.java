package com.acadlytic.modules.academic.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CloneCurriculumRequest(
        @NotBlank(message = "Version label is required.")
        @Size(max = 64, message = "Version label must not exceed 64 characters.")
        String versionLabel,

        @Min(value = 0, message = "Expected source version must be non-negative.")
        Long expectedSourceVersion
) {
}
