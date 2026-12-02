package com.acadlytic.modules.colleges.dto;

import java.util.List;

/**
 * Top-level response for GET /api/v1/college-registrations/my-application.
 * Combines college details, active editable revision, authoritative feedback from submitted revision,
 * resubmission caps, checklist, active documents, structured correction requests, and revision history.
 */
public record MyApplicationResponse(
        CollegeSummaryResponse college,
        CurrentRevisionResponse currentRevision,
        ReviewFeedbackResponse reviewFeedback,
        ResubmissionAllowanceResponse resubmission,
        OnboardingChecklistResponse checklist,
        List<DocumentResponse> activeDocuments,
        List<CorrectionRequestResponse> correctionRequests,
        List<RevisionSummaryResponse> revisionHistory
) {
    public MyApplicationResponse(
            CollegeSummaryResponse college,
            CurrentRevisionResponse currentRevision,
            ReviewFeedbackResponse reviewFeedback,
            ResubmissionAllowanceResponse resubmission,
            OnboardingChecklistResponse checklist,
            List<DocumentResponse> activeDocuments,
            List<RevisionSummaryResponse> revisionHistory
    ) {
        this(college, currentRevision, reviewFeedback, resubmission, checklist, activeDocuments, List.of(), revisionHistory);
    }
}
