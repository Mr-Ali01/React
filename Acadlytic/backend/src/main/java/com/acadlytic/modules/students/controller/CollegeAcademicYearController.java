package com.acadlytic.modules.students.controller;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.response.ApiResponse;
import com.acadlytic.modules.students.dto.AcademicYearResponse;
import com.acadlytic.modules.students.dto.AcademicYearSummaryResponse;
import com.acadlytic.modules.students.dto.AcademicYearVersionRequest;
import com.acadlytic.modules.students.dto.CreateAcademicYearRequest;
import com.acadlytic.modules.students.dto.UpdateAcademicYearRequest;
import com.acadlytic.modules.students.entity.AcademicYearStatus;
import com.acadlytic.modules.students.service.AcademicYearService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/college/academic-years")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
@Tag(name = "College Academic Years", description = "College-scoped Academic Year management APIs")
public class CollegeAcademicYearController {

    private final AcademicYearService academicYearService;

    public CollegeAcademicYearController(AcademicYearService academicYearService) {
        this.academicYearService = academicYearService;
    }

    @GetMapping("/summary")
    @Operation(summary = "Get academic year summary metrics for the authenticated college")
    public ApiResponse<AcademicYearSummaryResponse> getSummary() {
        return ApiResponse.success(
                "Academic year summary retrieved successfully.",
                academicYearService.getSummary());
    }

    @GetMapping
    @Operation(summary = "List academic years for the authenticated college")
    public ApiResponse<PageResponse<AcademicYearResponse>> listAcademicYears(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) AcademicYearStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success(
                "Academic years retrieved successfully.",
                academicYearService.listAcademicYears(search, status, page, size));
    }

    @GetMapping("/{academicYearId}")
    @Operation(summary = "Get academic year details")
    public ApiResponse<AcademicYearResponse> getAcademicYear(@PathVariable Long academicYearId) {
        return ApiResponse.success(
                "Academic year retrieved successfully.",
                academicYearService.getAcademicYear(academicYearId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new academic year")
    public ApiResponse<AcademicYearResponse> createAcademicYear(
            @Valid @RequestBody CreateAcademicYearRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Academic year created successfully.",
                academicYearService.createAcademicYear(request, httpRequest));
    }

    @PutMapping("/{academicYearId}")
    @Operation(summary = "Update an active academic year")
    public ApiResponse<AcademicYearResponse> updateAcademicYear(
            @PathVariable Long academicYearId,
            @Valid @RequestBody UpdateAcademicYearRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Academic year updated successfully.",
                academicYearService.updateAcademicYear(academicYearId, request, httpRequest));
    }

    @PostMapping("/{academicYearId}/set-current")
    @Operation(summary = "Set an active academic year as the college's current academic year")
    public ApiResponse<AcademicYearResponse> setCurrentAcademicYear(
            @PathVariable Long academicYearId,
            @Valid @RequestBody AcademicYearVersionRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Current academic year updated successfully.",
                academicYearService.setCurrentAcademicYear(academicYearId, request, httpRequest));
    }

    @PostMapping("/{academicYearId}/close")
    @Operation(summary = "Close a non-current academic year")
    public ApiResponse<AcademicYearResponse> closeAcademicYear(
            @PathVariable Long academicYearId,
            @Valid @RequestBody AcademicYearVersionRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Academic year closed successfully.",
                academicYearService.closeAcademicYear(academicYearId, request, httpRequest));
    }
}
