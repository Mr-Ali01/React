import type {
  CorrectionRequestDto,
  DocumentCategory,
  DocumentResponse,
  OnboardingChecklistResponse,
} from '@/types';

export const MANDATORY_DOCUMENT_CATEGORIES: DocumentCategory[] = [
  'UNIVERSITY_AFFILIATION_CERTIFICATE',
  'AUTHORIZED_SIGNATORY_ID',
];

export const ADDITIONAL_DOCUMENT_CATEGORIES: DocumentCategory[] = [
  'INSTITUTION_REGISTRATION_PROOF',
  'INSTITUTIONAL_AUTHORIZATION_LETTER',
  'ADDITIONAL_SUPPORTING_DOCUMENT',
];

export interface DocumentRequirementSummary {
  mandatoryCategories: DocumentCategory[];
  visibleAdditionalCategories: DocumentCategory[];
  requestedAdditionalCategories: DocumentCategory[];
  uploadedAdditionalCategories: DocumentCategory[];
  requiredCategories: DocumentCategory[];
  hasVisibleAdditional: boolean;
  hasRequestedAdditional: boolean;
  hasOpenAdditionalRequests: boolean;
  mandatoryUploadedCount: number;
  satisfiedRequiredCount: number;
  requiredTotalCount: number;
  requiredCompletionPercent: number;
  allowedUploadCategories: DocumentCategory[];
}

/**
 * Computes UX-BD-13..16 document visibility and applicable requirement readiness
 * from authoritative activeDocuments, correctionRequests, and checklist state.
 */
export function computeDocumentRequirements(
  activeDocuments: DocumentResponse[] = [],
  correctionRequests: CorrectionRequestDto[] = [],
  checklist?: OnboardingChecklistResponse | null
): DocumentRequirementSummary {
  const docCorrections = correctionRequests.filter(
    (c) =>
      c.targetType === 'ADDITIONAL_DOCUMENT' ||
      c.targetType === 'DOCUMENT_ISSUE'
  );

  const requestedAdditionalSet = new Set<DocumentCategory>();
  docCorrections.forEach((c) => {
    const isActiveRequest =
      !c.resolutionStatus ||
      c.resolutionStatus === 'OPEN' ||
      c.resolutionStatus === 'CARRIED_FORWARD' ||
      c.resolutionStatus === 'PENDING_REVIEW';
    if (
      isActiveRequest &&
      c.targetDocumentCategory &&
      ADDITIONAL_DOCUMENT_CATEGORIES.includes(c.targetDocumentCategory)
    ) {
      requestedAdditionalSet.add(c.targetDocumentCategory);
    }
  });

  const uploadedAdditionalSet = new Set<DocumentCategory>();
  activeDocuments.forEach((d) => {
    if (ADDITIONAL_DOCUMENT_CATEGORIES.includes(d.documentCategory)) {
      uploadedAdditionalSet.add(d.documentCategory);
    }
  });

  const visibleAdditionalCategories = ADDITIONAL_DOCUMENT_CATEGORIES.filter(
    (cat) => requestedAdditionalSet.has(cat) || uploadedAdditionalSet.has(cat)
  );

  const requestedAdditionalCategories = ADDITIONAL_DOCUMENT_CATEGORIES.filter(
    (cat) => requestedAdditionalSet.has(cat)
  );

  const uploadedAdditionalCategories = ADDITIONAL_DOCUMENT_CATEGORIES.filter(
    (cat) => uploadedAdditionalSet.has(cat)
  );

  const hasOpenAdditionalRequests = docCorrections.some(
    (c) =>
      c.targetDocumentCategory &&
      ADDITIONAL_DOCUMENT_CATEGORIES.includes(c.targetDocumentCategory) &&
      (c.resolutionStatus === 'OPEN' ||
        c.resolutionStatus === 'CARRIED_FORWARD' ||
        c.resolutionStatus === 'REJECTED')
  );

  const requiredCategories: DocumentCategory[] = [
    ...MANDATORY_DOCUMENT_CATEGORIES,
    ...requestedAdditionalCategories,
  ];

  const mandatoryUploadedCount = MANDATORY_DOCUMENT_CATEGORIES.filter((cat) =>
    activeDocuments.some((d) => d.documentCategory === cat)
  ).length;

  const satisfiedRequiredCount = requiredCategories.filter((cat) => {
    const hasNonRejected = activeDocuments.some(
      (d) => d.documentCategory === cat && d.verificationStatus !== 'REJECTED'
    );
    if (hasNonRejected) return true;
    // Preserve checklist.requiredDocumentsUploaded fallback for baseline mandatory docs
    if (
      MANDATORY_DOCUMENT_CATEGORIES.includes(cat) &&
      checklist?.requiredDocumentsUploaded &&
      activeDocuments.some((d) => d.documentCategory === cat)
    ) {
      return true;
    }
    return false;
  }).length;

  const requiredTotalCount = requiredCategories.length;
  const requiredCompletionPercent =
    requiredTotalCount > 0
      ? Math.round((satisfiedRequiredCount / requiredTotalCount) * 100)
      : 100;

  const allowedUploadCategories: DocumentCategory[] = [
    ...MANDATORY_DOCUMENT_CATEGORIES,
    ...visibleAdditionalCategories,
  ];

  return {
    mandatoryCategories: MANDATORY_DOCUMENT_CATEGORIES,
    visibleAdditionalCategories,
    requestedAdditionalCategories,
    uploadedAdditionalCategories,
    requiredCategories,
    hasVisibleAdditional: visibleAdditionalCategories.length > 0,
    hasRequestedAdditional: requestedAdditionalCategories.length > 0,
    hasOpenAdditionalRequests,
    mandatoryUploadedCount,
    satisfiedRequiredCount,
    requiredTotalCount,
    requiredCompletionPercent,
    allowedUploadCategories,
  };
}
