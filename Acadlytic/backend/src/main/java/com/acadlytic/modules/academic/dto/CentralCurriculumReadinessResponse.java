package com.acadlytic.modules.academic.dto;

import java.util.List;

public record CentralCurriculumReadinessResponse(
        boolean ready,
        List<ReadinessIssue> issues
) {
    public record ReadinessIssue(
            String code,
            Integer semesterNumber,
            String electiveGroupCode,
            String message
    ) {}
}
