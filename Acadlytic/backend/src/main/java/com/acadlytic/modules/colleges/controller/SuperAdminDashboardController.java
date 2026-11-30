package com.acadlytic.modules.colleges.controller;

import com.acadlytic.common.response.ApiResponse;
import com.acadlytic.modules.colleges.dto.SuperAdminDashboardSummaryResponse;
import com.acadlytic.modules.colleges.service.SuperAdminDashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read-only Super Admin Platform Dashboard Summary controller (UI-02).
 */
@RestController
@RequestMapping("/api/v1/super-admin/dashboard")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@Tag(name = "Super Admin Dashboard", description = "Platform governance summary metrics for Super Admin")
public class SuperAdminDashboardController {

    private final SuperAdminDashboardService superAdminDashboardService;

    public SuperAdminDashboardController(SuperAdminDashboardService superAdminDashboardService) {
        this.superAdminDashboardService = superAdminDashboardService;
    }

    @GetMapping("/summary")
    @Operation(summary = "Retrieve authoritative Super Admin dashboard summary metrics")
    public ApiResponse<SuperAdminDashboardSummaryResponse> getSummary() {
        return ApiResponse.success(superAdminDashboardService.getSummary());
    }
}
