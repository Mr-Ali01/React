package com.acadlytic.modules.students.dto;

import com.acadlytic.modules.students.entity.CourseBatchStatus;

import java.time.Instant;

public record CourseBatchResponse(
        Long id,
        Long collegeId,
        Long courseId,
        String courseCode,
        String courseName,
        int durationSemesters,
        Long curriculumId,
        int curriculumVersionNumber,
        String curriculumVersionLabel,
        Long academicYearId,
        String academicYearCode,
        String academicYearName,
        String code,
        String name,
        int intakeCapacity,
        boolean sectionRequired,
        long activeSectionCount,
        int totalActiveSectionCapacity,
        long currentStrength,
        boolean hasOperationalReferences,
        CourseBatchStatus status,
        Instant closedAt,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
}
