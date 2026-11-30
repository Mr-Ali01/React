package com.acadlytic.modules.colleges.dto;

/**
 * Read-only Super Admin platform dashboard summary DTO (UI-02).
 */
public record SuperAdminDashboardSummaryResponse(
        long totalColleges,
        long activeColleges,
        long suspendedColleges,
        long inactiveColleges,
        long pendingApprovals,
        long pendingAdminInvitations,
        long actionRequiredApplications,
        long totalApplications,
        long activeAdministrators,
        CollegeStatusDistribution statusDistribution
) {
    public record CollegeStatusDistribution(
            long active,
            long suspended,
            long inactive
    ) {}
}
