package com.acadlytic.modules.students.dto;

import com.acadlytic.modules.students.entity.ImportRowExecutionStatus;
import com.acadlytic.modules.students.entity.ImportRowValidationStatus;

import java.time.Instant;

public record StudentImportRowPreviewResponse(
        Long id,
        int importRowNumber,
        String hallTicketNumber,
        String fullName,
        String courseCode,
        String batchCode,
        String sectionCode,
        ImportRowValidationStatus validationStatus,
        ImportRowExecutionStatus executionStatus,
        boolean duplicateInFile,
        boolean duplicateInDatabase,
        String errorCode,
        String errorMessage,
        Long createdStudentId,
        Long createdEnrollmentId,
        Instant executedAt
) {
}
