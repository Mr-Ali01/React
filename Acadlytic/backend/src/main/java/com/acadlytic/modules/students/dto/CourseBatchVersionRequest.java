package com.acadlytic.modules.students.dto;

import jakarta.validation.constraints.NotNull;

public record CourseBatchVersionRequest(
        @NotNull(message = "Expected version is required.")
        Long expectedVersion
) {
}
