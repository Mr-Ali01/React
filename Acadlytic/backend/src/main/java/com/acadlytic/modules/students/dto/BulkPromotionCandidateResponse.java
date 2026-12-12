package com.acadlytic.modules.students.dto;

import com.acadlytic.modules.students.entity.StudentLifecycleStatus;

public record BulkPromotionCandidateResponse(
        Long enrollmentId,
        Long studentId,
        String studentCode,
        String hallTicketNumber,
        String fullName,
        String sectionCode,
        int currentSemesterNumber,
        Integer targetSemesterNumber,
        StudentLifecycleStatus lifecycleStatus,
        Long enrollmentVersion,
        boolean eligible,
        String ineligibilityCode,
        String ineligibilityReason
) {
}
