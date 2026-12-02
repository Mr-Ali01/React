package com.acadlytic.modules.colleges.dto;

/**
 * Live checklist status for College Owner restricted onboarding dashboard.
 */
public record OnboardingChecklistResponse(
        boolean emailVerified,
        boolean requiredDocumentsUploaded,
        boolean canSubmitForReview,
        boolean canStartCorrectionDraft,
        boolean isFrozenInReview,
        int requiredDocumentCount,
        int satisfiedRequiredDocumentCount,
        int openCorrectionCount,
        int addressedCorrectionCount
) {
    public OnboardingChecklistResponse(
            boolean emailVerified,
            boolean requiredDocumentsUploaded,
            boolean canSubmitForReview,
            boolean canStartCorrectionDraft,
            boolean isFrozenInReview
    ) {
        this(emailVerified, requiredDocumentsUploaded, canSubmitForReview, canStartCorrectionDraft, isFrozenInReview,
                2, requiredDocumentsUploaded ? 2 : 0, 0, 0);
    }
}
