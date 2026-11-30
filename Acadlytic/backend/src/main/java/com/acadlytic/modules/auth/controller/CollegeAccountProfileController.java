package com.acadlytic.modules.auth.controller;

import com.acadlytic.common.response.ApiResponse;
import com.acadlytic.modules.auth.dto.CollegeAccountProfileResponse;
import com.acadlytic.modules.auth.dto.UpdateCollegeAccountProfileRequest;
import com.acadlytic.modules.auth.service.CollegeAccountProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Self-service personal account profile controller for COLLEGE_ADMIN (UI-03).
 * Separate from institutional /api/v1/college/profile.
 */
@RestController
@RequestMapping("/api/v1/college/account/profile")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
@Tag(name = "College Account Profile", description = "Personal account profile view and update for COLLEGE_ADMIN")
public class CollegeAccountProfileController {

    private final CollegeAccountProfileService collegeAccountProfileService;

    public CollegeAccountProfileController(CollegeAccountProfileService collegeAccountProfileService) {
        this.collegeAccountProfileService = collegeAccountProfileService;
    }

    @GetMapping
    @Operation(summary = "Retrieve authenticated COLLEGE_ADMIN's own personal profile")
    public ApiResponse<CollegeAccountProfileResponse> getOwnAccountProfile() {
        return ApiResponse.success(collegeAccountProfileService.getOwnAccountProfile());
    }

    @PutMapping
    @Operation(summary = "Update authenticated COLLEGE_ADMIN's own firstName, lastName, and contactPhone")
    public ApiResponse<CollegeAccountProfileResponse> updateOwnAccountProfile(
            @Valid @RequestBody UpdateCollegeAccountProfileRequest request
    ) {
        return ApiResponse.success(
                "Personal profile updated successfully.",
                collegeAccountProfileService.updateOwnAccountProfile(request)
        );
    }
}
