package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.CentralSubjectRequestStatus;

import java.time.Instant;

public record CentralSubjectRequestResponse(
        Long id,
        Long originatingCollegeId,
        String originatingCollegeCode,
        String originatingCollegeName,
        Long originatingSubjectId,
        Long requestedByUserId,
        String requestedCode,
        String requestedName,
        String contextKey,
        AcademicUnitType unitType,
        CentralSubjectRequestStatus status,
        int requestCount,
        Long lastRequestedByCollegeId,
        Instant lastRequestedAt,
        Long resolvedCentralSubjectId,
        String resolvedCentralSubjectCode,
        String resolvedCentralSubjectName,
        Long reviewedByUserId,
        String reviewedByEmail,
        Instant reviewedAt,
        String decisionNote,
        String rejectionReason,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
}
