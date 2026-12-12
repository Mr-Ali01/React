package com.acadlytic.modules.students.dto;

import com.acadlytic.modules.students.entity.ElectiveSelectionStatus;
import com.acadlytic.modules.students.entity.SemesterEnrollmentStatus;

import java.time.Instant;
import java.util.List;

public record StudentSemesterEnrollmentResponse(
        Long id,
        Long enrollmentId,
        Long curriculumId,
        Long semesterId,
        Long academicYearId,
        String academicYearCode,
        int semesterNumber,
        Long sectionId,
        String sectionCodeSnapshot,
        String sectionNameSnapshot,
        Integer sectionRollNumber,
        SemesterEnrollmentStatus status,
        ElectiveSelectionStatus electiveSelectionStatus,
        Instant promotedAt,
        Long version,
        Instant createdAt,
        List<StudentSubjectAllocationResponse> subjectAllocations
) {
}
