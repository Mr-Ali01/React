package com.acadlytic.modules.students.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CorrectHallTicketRequest(
        @NotBlank(message = "Hall ticket number is required.")
        @Size(max = 64, message = "Hall ticket number must be at most 64 characters.")
        String hallTicketNumber,

        @NotBlank(message = "Correction reason is required.")
        @Size(max = 500, message = "Reason must be at most 500 characters.")
        String reason,

        @NotNull(message = "Expected version is required.")
        Long expectedVersion
) {
}
