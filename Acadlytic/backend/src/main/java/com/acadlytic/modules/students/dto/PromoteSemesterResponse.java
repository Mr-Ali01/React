package com.acadlytic.modules.students.dto;

public record PromoteSemesterResponse(
        StudentEnrollmentSummaryResponse enrollment,
        StudentSemesterEnrollmentResponse previousSemester,
        StudentSemesterEnrollmentResponse newSemester
) {
}
