package com.acadlytic.modules.students.dto;

import com.acadlytic.modules.students.entity.StudentLifecycleStatus;
import com.acadlytic.modules.students.entity.StudentStatus;

public record StudentDirectoryItemResponse(
        Long id,
        String studentCode,
        String hallTicketNumber,
        String fullName,
        String email,
        String phone,
        StudentStatus status,
        Long primaryEnrollmentId,
        String courseCode,
        String courseName,
        String batchCode,
        String sectionCode,
        String academicYearCode,
        Integer currentSemesterNumber,
        StudentLifecycleStatus lifecycleStatus
) {
}
