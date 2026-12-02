package com.acadlytic.modules.colleges.dto;

import com.acadlytic.modules.colleges.entity.CollegeApprovalStatus;

import java.time.Instant;

/**
 * Summary item for the Super Admin approval queue.
 */
public record ReviewQueueItemResponse(
        Long collegeId,
        String collegeCode,
        String legalName,
        Long registrationId,
        int versionNumber,
        CollegeApprovalStatus status,
        Instant submittedForReviewAt,
        String adminName,
        String adminEmail,
        int resubmissionCount,
        int actionRequiredCount,
        long documentCount,
        String affiliatedUniversityName,
        int acceptedDocCount,
        int pendingDocCount,
        int rejectedDocCount,
        int requiredDocCount,
        boolean readyForApproval,
        Instant lastActivityAt
) {
    public ReviewQueueItemResponse(
            Long collegeId,
            String collegeCode,
            String legalName,
            Long registrationId,
            int versionNumber,
            CollegeApprovalStatus status,
            Instant submittedForReviewAt,
            String adminName,
            String adminEmail,
            int resubmissionCount,
            int actionRequiredCount,
            long documentCount
    ) {
        this(collegeId, collegeCode, legalName, registrationId, versionNumber, status, submittedForReviewAt,
                adminName, adminEmail, resubmissionCount, actionRequiredCount, documentCount,
                null, 0, 0, 0, 2, false, submittedForReviewAt);
    }
}
