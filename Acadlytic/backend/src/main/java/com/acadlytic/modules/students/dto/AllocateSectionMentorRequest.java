package com.acadlytic.modules.students.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AllocateSectionMentorRequest(
        @NotNull(message = "Mentor is required.")
        Long mentorId,

        @Min(value = 1, message = "Roll start must be at least 1.")
        int rollStart,

        @Min(value = 1, message = "Roll end must be at least 1.")
        int rollEnd
) {
}
