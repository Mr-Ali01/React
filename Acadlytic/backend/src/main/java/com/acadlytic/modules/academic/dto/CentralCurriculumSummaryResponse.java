package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.CentralTemplateVerificationStatus;
import com.acadlytic.modules.academic.entity.CurriculumStatus;

public record CentralCurriculumSummaryResponse(
        Long id,
        Long universityId,
        Long centralCourseId,
        Integer versionNumber,
        String versionLabel,
        String schemeLabel,
        String academicYearRef,
        Integer durationSemesters,
        String syllabusSourceTitle,
        String syllabusSourceUrl,
        CentralTemplateVerificationStatus verificationStatus,
        CurriculumStatus status,
        Long version
) {}
