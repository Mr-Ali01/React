package com.acadlytic.modules.students.dto;

import java.time.Instant;

public record StudentDocumentResponse(
        Long id,
        Long studentId,
        String documentType,
        String originalFilename,
        String mimeType,
        long fileSizeBytes,
        String sha256Checksum,
        Instant createdAt
) {
}
