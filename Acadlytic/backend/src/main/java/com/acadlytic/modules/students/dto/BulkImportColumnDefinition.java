package com.acadlytic.modules.students.dto;

public record BulkImportColumnDefinition(
        String key,
        String label,
        boolean required,
        String description,
        String sampleValue
) {
}
