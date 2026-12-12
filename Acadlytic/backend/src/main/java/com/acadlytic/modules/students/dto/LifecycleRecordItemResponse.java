package com.acadlytic.modules.students.dto;

import com.acadlytic.modules.students.entity.StudentLifecycleStatus;

import java.time.Instant;
import java.util.List;

public record LifecycleRecordItemResponse(
        Long enrollmentId,
        Long studentId,
        String studentCode,
        String hallTicketNumber,
        String fullName,
        Long courseId,
        String courseCode,
        String courseName,
        Long batchId,
        String batchCode,
        Long sectionId,
        String sectionCode,
        Integer sectionRollNumber,
        int currentSemesterNumber,
        int durationSemesters,
        StudentLifecycleStatus lifecycleStatus,
        Long enrollmentVersion,
        Instant updatedAt,
        List<StudentLifecycleStatus> allowedTransitions
) {
}
