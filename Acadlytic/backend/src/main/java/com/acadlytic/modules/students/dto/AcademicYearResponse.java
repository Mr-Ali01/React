package com.acadlytic.modules.students.dto;

import com.acadlytic.modules.students.entity.AcademicYearStatus;

import java.time.Instant;
import java.time.LocalDate;

public record AcademicYearResponse(
        Long id,
        Long collegeId,
        String code,
        String name,
        LocalDate startDate,
        LocalDate endDate,
        boolean current,
        AcademicYearStatus status,
        boolean hasOperationalReferences,
        Instant closedAt,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
}
