package com.acadlytic.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request DTO for accepting a College Admin invitation token and setting an initial password
 * (Phase 04, Module 4.4).
 */
public record AcceptInvitationRequest(
        @NotBlank(message = "Invitation token is required")
        String token,

        @NotBlank(message = "Password is required")
        String password
) {
}
