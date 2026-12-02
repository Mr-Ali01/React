package com.acadlytic.modules.colleges.dto;

/**
 * Read-only Super Admin platform dashboard summary DTO (UI-02 + B1).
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
        long readyForDecisionCount,
        long needsDocumentReviewCount,
        CollegeStatusDistribution statusDistribution
) {
    public SuperAdminDashboardSummaryResponse(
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
        this(totalColleges, activeColleges, suspendedColleges, inactiveColleges, pendingApprovals,
                pendingAdminInvitations, actionRequiredApplications, totalApplications, activeAdministrators,
                0L, 0L, statusDistribution);
    }

    public record CollegeStatusDistribution(
            long active,
            long suspended,
            long inactive
    ) {}
}
