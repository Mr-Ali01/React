package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.CentralTemplateVerificationStatus;
import com.acadlytic.modules.academic.entity.CurriculumStatus;

import java.util.List;

public record CentralCurriculumDetailResponse(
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
        Long version,
        List<CentralSemesterDetailResponse> semesters,
        Long clonedFromCentralCurriculumId,
        CentralCurriculumReadinessResponse readiness
) {
    public CentralCurriculumDetailResponse(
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
            Long version,
            List<CentralSemesterDetailResponse> semesters) {
        this(id, universityId, centralCourseId, versionNumber, versionLabel, schemeLabel,
                academicYearRef, durationSemesters, syllabusSourceTitle, syllabusSourceUrl,
                verificationStatus, status, version, semesters, null, null);
    }
}
