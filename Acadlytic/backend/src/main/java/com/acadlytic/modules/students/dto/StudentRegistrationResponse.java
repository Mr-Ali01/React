package com.acadlytic.modules.students.dto;

public record StudentRegistrationResponse(
        StudentProfileResponse student,
        StudentEnrollmentSummaryResponse enrollment,
        StudentSemesterEnrollmentResponse semesterEnrollment
) {
}
