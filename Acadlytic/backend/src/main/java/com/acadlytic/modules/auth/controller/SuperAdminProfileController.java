package com.acadlytic.modules.auth.controller;

import com.acadlytic.common.response.ApiResponse;
import com.acadlytic.modules.auth.dto.SuperAdminProfileResponse;
import com.acadlytic.modules.auth.dto.UpdateSuperAdminProfileRequest;
import com.acadlytic.modules.auth.service.SuperAdminProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/super-admin/profile")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@Tag(name = "Super Admin Profile", description = "Self-service profile view and update for SUPER_ADMIN")
public class SuperAdminProfileController {

    private final SuperAdminProfileService superAdminProfileService;

    public SuperAdminProfileController(SuperAdminProfileService superAdminProfileService) {
        this.superAdminProfileService = superAdminProfileService;
    }

    @GetMapping
    @Operation(summary = "Retrieve authenticated SUPER_ADMIN's own profile")
    public ApiResponse<SuperAdminProfileResponse> getOwnProfile() {
        return ApiResponse.success(superAdminProfileService.getOwnProfile());
    }

    @PutMapping
    @Operation(summary = "Update authenticated SUPER_ADMIN's own name and contact phone")
    public ApiResponse<SuperAdminProfileResponse> updateOwnProfile(
            @Valid @RequestBody UpdateSuperAdminProfileRequest request
    ) {
        return ApiResponse.success("Profile updated successfully.", superAdminProfileService.updateOwnProfile(request));
    }
}
