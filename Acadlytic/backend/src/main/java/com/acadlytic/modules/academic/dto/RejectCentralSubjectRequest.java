package com.acadlytic.modules.academic.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RejectCentralSubjectRequest(
        @NotBlank(message = "Rejection reason is required.")
        @Size(max = 500, message = "Rejection reason must not exceed 500 characters.")
        String rejectionReason,

        @NotNull(message = "Expected version is required.")
        @Min(value = 0, message = "Expected version must be non-negative.")
        Long expectedVersion
) {
}
