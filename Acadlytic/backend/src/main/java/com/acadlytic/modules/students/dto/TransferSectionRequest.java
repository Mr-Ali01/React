package com.acadlytic.modules.students.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TransferSectionRequest(
        Long targetSectionId,

        @Min(value = 1, message = "Section roll number must be at least 1.")
        Integer newSectionRollNumber,

        @NotBlank(message = "Reason for section transfer is required.")
        @Size(max = 500, message = "Reason must be at most 500 characters.")
        String reason,

        @NotNull(message = "Expected enrollment version is required.")
        Long expectedEnrollmentVersion
) {
}
