package com.acadlytic.modules.students.dto;

import java.util.List;

public record StudentImportTemplateMetadataResponse(
        List<BulkImportColumnDefinition> columns,
        List<CourseOption> courses,
        List<BatchOption> batches,
        List<SectionOption> sections
) {
    public record CourseOption(Long id, String code, String name, int durationSemesters) {}
    public record BatchOption(Long id, String code, String name, String courseCode, String academicYearCode, boolean sectionRequired) {}
    public record SectionOption(Long id, String code, String name, String batchCode, int capacity) {}
}
