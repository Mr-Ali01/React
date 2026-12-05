package com.acadlytic.modules.academic.dto;

import java.time.Instant;
import java.util.List;

public record SemesterDetailResponse(
        Long id,
        Long curriculumId,
        Integer semesterNumber,
        String name,
        Long version,
        Instant createdAt,
        Instant updatedAt,
        List<ElectiveGroupResponse> electiveGroups,
        List<CurriculumSubjectResponse> subjects,
        SemesterCreditSummary creditSummary
) {
}
