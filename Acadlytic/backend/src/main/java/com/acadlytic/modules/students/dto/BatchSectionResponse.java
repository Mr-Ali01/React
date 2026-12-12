package com.acadlytic.modules.students.dto;

import com.acadlytic.modules.students.entity.BatchSectionStatus;

import java.time.Instant;
import java.util.List;

public record BatchSectionResponse(
        Long id,
        Long collegeId,
        Long batchId,
        String batchCode,
        String batchName,
        Long courseId,
        String courseCode,
        String courseName,
        String code,
        String name,
        int capacity,
        long currentStrength,
        boolean hasOperationalReferences,
        BatchSectionStatus status,
        List<SectionMentorAllocationResponse> activeMentorAllocations,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
}
