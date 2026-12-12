package com.acadlytic.modules.students.dto;

public record StudentDirectorySummaryResponse(
        long totalStudents,
        long activeStudents,
        long draftStudents,
        long inactiveStudents,
        long activeEnrollments
) {
}
