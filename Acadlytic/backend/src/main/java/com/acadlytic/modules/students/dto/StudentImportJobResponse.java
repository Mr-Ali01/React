package com.acadlytic.modules.students.dto;

import com.acadlytic.modules.students.entity.ImportFileFormat;
import com.acadlytic.modules.students.entity.ImportJobStatus;

import java.time.Instant;
import java.util.List;

public record StudentImportJobResponse(
        Long id,
        String sourceFilename,
        ImportFileFormat fileFormat,
        ImportJobStatus status,
        int totalRows,
        int validRows,
        int invalidRows,
        int duplicateRows,
        int succeededRows,
        int failedRows,
        int skippedRows,
        int pendingRows,
        Instant startedAt,
        Instant completedAt,
        Instant expiresAt,
        Long version,
        Instant createdAt,
        List<StudentImportRowPreviewResponse> rows
) {
}
