package com.acadlytic.modules.colleges.service;

import com.acadlytic.modules.colleges.dto.SuperAdminDashboardSummaryResponse;
import com.acadlytic.modules.colleges.dto.SuperAdminDashboardSummaryResponse.CollegeStatusDistribution;
import com.acadlytic.modules.colleges.entity.CollegeStatus;
import com.acadlytic.modules.colleges.repository.CollegeRegistrationRepository;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only aggregation service for Super Admin Dashboard Summary (UI-02).
 */
@Service
@Transactional(readOnly = true)
public class SuperAdminDashboardService {

    private final CollegeRepository collegeRepository;
    private final CollegeRegistrationRepository collegeRegistrationRepository;

    public SuperAdminDashboardService(
            CollegeRepository collegeRepository,
            CollegeRegistrationRepository collegeRegistrationRepository) {
        this.collegeRepository = collegeRepository;
        this.collegeRegistrationRepository = collegeRegistrationRepository;
    }

    public SuperAdminDashboardSummaryResponse getSummary() {
        long activeColleges = collegeRepository.countApprovedCollegesByStatus(CollegeStatus.ACTIVE);
        long suspendedColleges = collegeRepository.countApprovedCollegesByStatus(CollegeStatus.SUSPENDED);
        long inactiveColleges = collegeRepository.countApprovedCollegesByStatus(CollegeStatus.INACTIVE);
        long totalColleges = collegeRepository.countApprovedColleges();

        long pendingApprovals = collegeRegistrationRepository.countPendingApprovals();
        long actionRequiredApplications = collegeRegistrationRepository.countActionRequiredApplications();
        long pendingAdminInvitations = collegeRepository.countPendingAdminInvitations();
        long totalApplications = collegeRepository.countTotalApplications();
        long activeAdministrators = collegeRepository.countActiveCollegeAdministrators();

        return new SuperAdminDashboardSummaryResponse(
                totalColleges,
                activeColleges,
                suspendedColleges,
                inactiveColleges,
                pendingApprovals,
                pendingAdminInvitations,
                actionRequiredApplications,
                totalApplications,
                activeAdministrators,
                new CollegeStatusDistribution(activeColleges, suspendedColleges, inactiveColleges)
        );
    }
}
