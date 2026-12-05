package com.acadlytic.modules.academic.controller;

import com.acadlytic.common.response.ApiResponse;
import com.acadlytic.modules.academic.dto.AcademicSummaryResponse;
import com.acadlytic.modules.academic.service.AcademicSummaryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/academic/summary")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
@Tag(name = "Academic Summary", description = "Tenant-scoped academic structure summary counts")
public class AcademicSummaryController {

    private final AcademicSummaryService summaryService;

    public AcademicSummaryController(AcademicSummaryService summaryService) {
        this.summaryService = summaryService;
    }

    @GetMapping
    @Operation(summary = "Retrieve academic structure summary counts for the authenticated college")
    public ApiResponse<AcademicSummaryResponse> getSummary() {
        return ApiResponse.success("Academic summary retrieved successfully.", summaryService.getSummary());
    }
}
