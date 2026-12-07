package com.acadlytic.modules.academic.dto;

import java.util.List;

public record CentralSemesterDetailResponse(
        Long id,
        Integer semesterNumber,
        String name,
        List<CentralElectiveGroupResponse> electiveGroups,
        List<CentralCurriculumSubjectResponse> subjects
) {}
