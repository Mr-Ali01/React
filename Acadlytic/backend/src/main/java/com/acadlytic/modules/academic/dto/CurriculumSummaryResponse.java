package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.CourseDegreeType;
import com.acadlytic.modules.academic.entity.CurriculumStatus;

import java.time.Instant;

public record CurriculumSummaryResponse(
        Long id,
        Long courseId,
        Integer versionNumber,
        String versionLabel,
        String snapshotCourseCode,
        String snapshotCourseName,
        CourseDegreeType snapshotDegreeType,
        Integer durationSemesters,
        CurriculumStatus status,
        Long clonedFromCurriculumId,
        Long sourceCentralCurriculumId,
        String sourceSchemeLabel,
        Instant publishedAt,
        Instant archivedAt,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
}
