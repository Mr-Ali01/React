package com.acadlytic.modules.academic.controller;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.response.ApiResponse;
import com.acadlytic.modules.academic.dto.CreateUniversityRequest;
import com.acadlytic.modules.academic.dto.ReconcileCollegeUniversityRequest;
import com.acadlytic.modules.academic.dto.UniversityResponse;
import com.acadlytic.modules.academic.dto.UpdateAcademicStatusRequest;
import com.acadlytic.modules.academic.dto.UpdateUniversityRequest;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.service.UniversityMasterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/super-admin")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@Tag(name = "Super Admin Universities", description = "University master management and college university affiliation reconciliation")
public class SuperAdminUniversityController {

    private final UniversityMasterService universityMasterService;

    public SuperAdminUniversityController(UniversityMasterService universityMasterService) {
        this.universityMasterService = universityMasterService;
    }

    @GetMapping("/universities")
    @Operation(summary = "List universities")
    public ApiResponse<PageResponse<UniversityResponse>> listUniversities(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) AcademicRecordStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(
                "Universities retrieved successfully.",
                universityMasterService.listUniversities(search, status, page, size));
    }

    @GetMapping("/universities/{id}")
    @Operation(summary = "Get university by ID")
    public ApiResponse<UniversityResponse> getUniversity(@PathVariable Long id) {
        return ApiResponse.success(
                "University retrieved successfully.",
                universityMasterService.getUniversity(id));
    }

    @PostMapping("/universities")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a university")
    public ApiResponse<UniversityResponse> createUniversity(
            @Valid @RequestBody CreateUniversityRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "University created successfully.",
                universityMasterService.createUniversity(request, httpRequest));
    }

    @PutMapping("/universities/{id}")
    @Operation(summary = "Update a university")
    public ApiResponse<UniversityResponse> updateUniversity(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUniversityRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "University updated successfully.",
                universityMasterService.updateUniversity(id, request, httpRequest));
    }

    @PatchMapping("/universities/{id}/status")
    @Operation(summary = "Update university status")
    public ApiResponse<UniversityResponse> updateUniversityStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAcademicStatusRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "University status updated successfully.",
                universityMasterService.updateUniversityStatus(id, request, httpRequest));
    }

    @PatchMapping("/colleges/{collegeId}/university")
    @Operation(summary = "Reconcile a college's official university affiliation")
    public ApiResponse<Map<String, Object>> reconcileCollegeUniversity(
            @PathVariable Long collegeId,
            @Valid @RequestBody ReconcileCollegeUniversityRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "College university affiliation reconciled successfully.",
                universityMasterService.reconcileCollegeUniversity(collegeId, request, httpRequest));
    }
}
