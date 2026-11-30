package com.acadlytic.modules.colleges.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TargetAdminActionRequest(
        @NotNull(message = "Expected college version is required")
        Long expectedCollegeVersion,

        @NotNull(message = "Expected target user ID is required")
        Long expectedTargetUserId,

        @Size(max = 500)
        String reason
) {}
