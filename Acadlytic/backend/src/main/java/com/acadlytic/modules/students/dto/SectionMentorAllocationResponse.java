package com.acadlytic.modules.students.dto;

import com.acadlytic.modules.students.entity.MentorAllocationStatus;

import java.time.Instant;

public record SectionMentorAllocationResponse(
        Long id,
        Long collegeId,
        Long sectionId,
        Long mentorId,
        String mentorStaffCode,
        String mentorFullName,
        String mentorDepartment,
        int rollStart,
        int rollEnd,
        MentorAllocationStatus status,
        Instant effectiveFrom,
        Instant effectiveTo,
        Long version
) {
}
