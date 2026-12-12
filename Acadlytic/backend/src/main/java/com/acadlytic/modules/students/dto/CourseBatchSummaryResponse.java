package com.acadlytic.modules.students.dto;

public record CourseBatchSummaryResponse(
        long totalBatches,
        long activeBatches,
        long totalCoursesWithBatches,
        long totalStudents
) {
}
