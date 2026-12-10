package com.acadlytic.modules.academic.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateCentralCurriculumRequest(
        @NotBlank @Size(max = 64) String versionLabel,
        @NotBlank @Size(max = 64) String schemeLabel,
        @Size(max = 64) String academicYearRef,
        @NotNull @Min(1) @Max(20) Integer durationSemesters,
        @Size(max = 255) String syllabusSourceTitle,
        @Size(max = 512) String syllabusSourceUrl,
        Long universityId,
        Boolean platformDefault
) {
    public CreateCentralCurriculumRequest(
            String versionLabel,
            String schemeLabel,
            String academicYearRef,
            Integer durationSemesters,
            String syllabusSourceTitle,
            String syllabusSourceUrl) {
        this(versionLabel, schemeLabel, academicYearRef, durationSemesters, syllabusSourceTitle, syllabusSourceUrl, null, null);
    }
}
