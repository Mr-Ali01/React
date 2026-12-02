package com.acadlytic.modules.colleges.service;

import com.acadlytic.modules.colleges.dto.SuperAdminDashboardSummaryResponse;
import com.acadlytic.modules.colleges.dto.SuperAdminDashboardSummaryResponse.CollegeStatusDistribution;
import com.acadlytic.modules.colleges.entity.CollegeApprovalStatus;
import com.acadlytic.modules.colleges.entity.CollegeCorrectionRequest;
import com.acadlytic.modules.colleges.entity.CollegeRegistration;
import com.acadlytic.modules.colleges.entity.CollegeRegistrationDocument;
import com.acadlytic.modules.colleges.entity.CollegeStatus;
import com.acadlytic.modules.colleges.entity.CorrectionResolutionStatus;
import com.acadlytic.modules.colleges.entity.CorrectionTargetType;
import com.acadlytic.modules.colleges.entity.DocumentCategory;
import com.acadlytic.modules.colleges.repository.CollegeCorrectionRequestRepository;
import com.acadlytic.modules.colleges.repository.CollegeRegistrationDocumentRepository;
import com.acadlytic.modules.colleges.repository.CollegeRegistrationRepository;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Read-only aggregation service for Super Admin Dashboard Summary (UI-02 + B1).
 */
@Service
@Transactional(readOnly = true)
public class SuperAdminDashboardService {

    private final CollegeRepository collegeRepository;
    private final CollegeRegistrationRepository collegeRegistrationRepository;

    @Autowired(required = false)
    private CollegeRegistrationDocumentRepository collegeRegistrationDocumentRepository;

    @Autowired(required = false)
    private CollegeCorrectionRequestRepository collegeCorrectionRequestRepository;

    @Autowired(required = false)
    private ApplicationReadinessService applicationReadinessService;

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

        long readyForDecisionCount = 0L;
        long needsDocumentReviewCount = 0L;

        if (collegeRegistrationDocumentRepository != null && applicationReadinessService != null) {
            List<CollegeRegistration> pendingRegs = collegeRegistrationRepository
                    .findEligibleApprovalQueue(null, null, null, null, null).stream()
                    .filter(cr -> cr.getStatus() == CollegeApprovalStatus.PENDING)
                    .toList();
            if (!pendingRegs.isEmpty()) {
                List<Long> regIds = pendingRegs.stream().map(CollegeRegistration::getId).toList();
                Map<Long, List<CollegeRegistrationDocument>> docsByRegId = collegeRegistrationDocumentRepository
                        .findByRegistrationIdIn(regIds).stream()
                        .collect(Collectors.groupingBy(CollegeRegistrationDocument::getRegistrationId));

                for (CollegeRegistration cr : pendingRegs) {
                    List<CollegeRegistrationDocument> activeDocs = applicationReadinessService
                            .filterActiveDocuments(docsByRegId.getOrDefault(cr.getId(), Collections.emptyList()));
                    Set<DocumentCategory> requiredCond = collegeCorrectionRequestRepository == null
                            ? Collections.emptySet()
                            : collegeCorrectionRequestRepository
                                    .findByCollegeIdAndResolutionStatusInOrderByIdAsc(
                                            cr.getCollegeId(),
                                            List.of(CorrectionResolutionStatus.OPEN,
                                                    CorrectionResolutionStatus.PENDING_REVIEW,
                                                    CorrectionResolutionStatus.CARRIED_FORWARD))
                                    .stream()
                                    .filter(c -> c.getTargetType() == CorrectionTargetType.ADDITIONAL_DOCUMENT
                                            && c.getTargetDocumentCategory() != null)
                                    .map(CollegeCorrectionRequest::getTargetDocumentCategory)
                                    .collect(Collectors.toSet());
                    ApplicationReadinessService.ReviewerReadinessSummary summary = applicationReadinessService
                            .computeReviewerReadiness(activeDocs, requiredCond);
                    if (summary.readyForApproval()) {
                        readyForDecisionCount++;
                    } else if (summary.pendingCount() > 0) {
                        needsDocumentReviewCount++;
                    }
                }
            }
        }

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
                readyForDecisionCount,
                needsDocumentReviewCount,
                new CollegeStatusDistribution(activeColleges, suspendedColleges, inactiveColleges)
        );
    }
}
