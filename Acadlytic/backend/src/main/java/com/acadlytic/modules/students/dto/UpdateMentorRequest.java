package com.acadlytic.modules.students.dto;

import com.acadlytic.modules.students.entity.MentorStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateMentorRequest(
        @NotBlank(message = "Staff code is required.")
        @Size(max = 32, message = "Staff code must be at most 32 characters.")
        String staffCode,

        @NotBlank(message = "Full name is required.")
        @Size(max = 150, message = "Full name must be at most 150 characters.")
        String fullName,

        @Email(message = "Email must be valid.")
        @Size(max = 255, message = "Email must be at most 255 characters.")
        String email,

        @Size(max = 30, message = "Phone must be at most 30 characters.")
        String phone,

        @Size(max = 120, message = "Department must be at most 120 characters.")
        String department,

        @NotNull(message = "Status is required.")
        MentorStatus status,

        @NotNull(message = "Expected version is required.")
        Long expectedVersion
) {
}
