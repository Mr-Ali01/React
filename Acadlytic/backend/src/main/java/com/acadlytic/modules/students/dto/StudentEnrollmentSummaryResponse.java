package com.acadlytic.modules.students.dto;

import com.acadlytic.modules.students.entity.StudentLifecycleStatus;

import java.time.Instant;
import java.time.LocalDate;

public record StudentEnrollmentSummaryResponse(
        Long id,
        Long collegeId,
        Long studentId,
        Long courseId,
        String courseCode,
        String courseName,
        Long curriculumId,
        int curriculumVersionNumber,
        String curriculumVersionLabel,
        Long academicYearId,
        String academicYearCode,
        String academicYearName,
        Long batchId,
        String batchCode,
        String batchName,
        Long sectionId,
        String sectionCode,
        String sectionName,
        String hallTicketNumber,
        Integer sectionRollNumber,
        LocalDate admissionDate,
        int startingSemesterNumber,
        int currentSemesterNumber,
        StudentLifecycleStatus lifecycleStatus,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
}
