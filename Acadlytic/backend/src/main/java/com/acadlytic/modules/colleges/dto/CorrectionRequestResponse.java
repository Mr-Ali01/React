package com.acadlytic.modules.colleges.dto;

import com.acadlytic.modules.colleges.entity.CollegeCorrectionRequest;
import com.acadlytic.modules.colleges.entity.CorrectionResolutionStatus;
import com.acadlytic.modules.colleges.entity.CorrectionTargetType;
import com.acadlytic.modules.colleges.entity.DocumentCategory;

import java.time.Instant;

public record CorrectionRequestResponse(
        Long id,
        Long sourceRegistrationId,
        CorrectionTargetType targetType,
        DocumentCategory targetDocumentCategory,
        Long targetDocumentId,
        String targetDocumentFilename,
        Long targetDocumentFileSizeBytes,
        String targetSectionOrField,
        String reason,
        String instructions,
        boolean clarificationAllowed,
        String applicantExplanation,
        Long addressedInRevisionId,
        Long resolvedInRevisionId,
        CorrectionResolutionStatus resolutionStatus,
        boolean draftAddressed,
        Instant createdAt
) {
    public static CorrectionRequestResponse from(CollegeCorrectionRequest entity) {
        return from(entity, entity.getApplicantExplanation(), null, null, false);
    }

    public static CorrectionRequestResponse from(
            CollegeCorrectionRequest entity,
            String effectiveExplanation,
            String targetDocumentFilename,
            Long targetDocumentFileSizeBytes,
            boolean draftAddressed
    ) {
        return new CorrectionRequestResponse(
                entity.getId(),
                entity.getSourceRegistrationId(),
                entity.getTargetType(),
                entity.getTargetDocumentCategory(),
                entity.getTargetDocumentId(),
                targetDocumentFilename,
                targetDocumentFileSizeBytes,
                entity.getTargetSectionOrField(),
                entity.getReason(),
                entity.getInstructions(),
                entity.isClarificationAllowed(),
                effectiveExplanation,
                entity.getAddressedInRevisionId(),
                entity.getResolvedInRevisionId(),
                entity.getResolutionStatus(),
                draftAddressed,
                entity.getCreatedAt()
        );
    }
}
