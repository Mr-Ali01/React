package com.acadlytic.modules.academic.dto;

import java.util.List;

public record CentralCatalogDiscoveryResponse(
        CentralCourseResponse course,
        List<CentralCurriculumSummaryResponse> publishedTemplates
) {}
