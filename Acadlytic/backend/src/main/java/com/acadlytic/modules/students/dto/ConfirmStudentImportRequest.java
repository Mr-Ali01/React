package com.acadlytic.modules.students.dto;

import jakarta.validation.constraints.NotNull;

public record ConfirmStudentImportRequest(
        @NotNull(message = "Admission mode is required.")
        RegistrationMode mode,

        Long expectedVersion
) {
}
