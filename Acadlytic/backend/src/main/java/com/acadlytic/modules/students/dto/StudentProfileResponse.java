package com.acadlytic.modules.students.dto;

import com.acadlytic.modules.students.entity.StudentGender;
import com.acadlytic.modules.students.entity.StudentStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record StudentProfileResponse(
        Long id,
        Long collegeId,
        String studentCode,
        String fullName,
        LocalDate dateOfBirth,
        StudentGender gender,
        String email,
        String phone,
        String guardianName,
        String guardianPhone,
        String addressLine,
        String universityRegistrationNumber,
        StudentStatus status,
        Long version,
        Instant createdAt,
        Instant updatedAt,
        List<StudentEnrollmentSummaryResponse> enrollments,
        List<StudentDocumentResponse> documents,
        List<StudentLifecycleEventResponse> lifecycleEvents
) {
}
