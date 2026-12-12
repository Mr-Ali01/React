package com.acadlytic.modules.students.dto;

import com.acadlytic.modules.students.entity.BatchSectionStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateBatchSectionRequest(
        @NotBlank(message = "Section code is required.")
        @Size(max = 32, message = "Section code must be at most 32 characters.")
        String code,

        @NotBlank(message = "Section name is required.")
        @Size(max = 150, message = "Section name must be at most 150 characters.")
        String name,

        @Min(value = 1, message = "Section capacity must be at least 1.")
        int capacity,

        @NotNull(message = "Status is required.")
        BatchSectionStatus status,

        @NotNull(message = "Expected version is required.")
        Long expectedVersion
) {
}
