import React, { useState } from 'react';
import {
  AlertTriangle,
  ArrowRight,
  CheckCircle2,
  Clock,
  FileText,
  Info,
  Lock,
  XCircle,
} from 'lucide-react';
import { Button } from '@/components/ui/Button';
import { DocumentStatusBadge } from './DocumentStatusBadge';
import { DocumentPreviewReviewModal } from './DocumentPreviewReviewModal';
import { DocumentReviewDecisionModal } from './DocumentReviewDecisionModal';
import type {
  CollegeApprovalStatus,
  DocumentCategory,
  DocumentResponse,
  DocumentVerificationProvenance,
  DocumentVerificationStatus,
} from '@/types';

export const REVIEW_DOCUMENT_CATEGORY_LABELS: Record<DocumentCategory, string> = {
  INSTITUTION_REGISTRATION_PROOF: 'Institution Registration Proof',
  AUTHORIZED_SIGNATORY_ID: 'Authorized Signatory ID',
  UNIVERSITY_AFFILIATION_CERTIFICATE: 'University Affiliation Certificate',
  INSTITUTIONAL_AUTHORIZATION_LETTER: 'Institutional Authorization Letter',
  ADDITIONAL_SUPPORTING_DOCUMENT: 'Additional Supporting Document',
};

const CATEGORY_DESCRIPTIONS: Record<DocumentCategory, string> = {
  UNIVERSITY_AFFILIATION_CERTIFICATE:
    'Affiliation proof with a recognized university.',
  AUTHORIZED_SIGNATORY_ID:
    'Photo ID proof of the authorized signatory.',
  INSTITUTION_REGISTRATION_PROOF:
    'Legal registration or trust/society proof.',
  INSTITUTIONAL_AUTHORIZATION_LETTER:
    'Authorization letter for the institution representative.',
  ADDITIONAL_SUPPORTING_DOCUMENT:
    'Additional supporting or compliance document.',
};

export const MANDATORY_DOCUMENT_CATEGORIES: DocumentCategory[] = [
  'UNIVERSITY_AFFILIATION_CERTIFICATE',
  'AUTHORIZED_SIGNATORY_ID',
];

export const VALID_VERIFICATION_STATUSES: readonly (
  | DocumentVerificationStatus
  | string
)[] = ['PENDING', 'ACCEPTED', 'REJECTED'];

export const VALID_VERIFICATION_PROVENANCES: readonly (
  | DocumentVerificationProvenance
  | string
)[] = [
    'NOT_REVIEWED',
    'DIRECT_REVIEW',
    'CARRIED_FORWARD',
    'LEGACY_COLLEGE_APPROVAL',
  ];

export function formatBytes(bytes: number, decimals = 1): string {
  if (bytes === 0) return '0 Bytes';
  const k = 1024;
  const dm = decimals < 0 ? 0 : decimals;
  const sizes = ['Bytes', 'KB', 'MB', 'GB'];
  const i = Math.floor(Math.log(bytes) / Math.log(k));
  return `${parseFloat((bytes / Math.pow(k, i)).toFixed(dm))} ${sizes[i]}`;
}

export interface DocumentReadinessAssessment {
  isReadyForApproval: boolean;
  totalDocuments: number;
  acceptedCount: number;
  pendingCount: number;
  rejectedCount: number;
  missingMandatoryCategories: DocumentCategory[];
  hasMandatoryDocuments: boolean;
  hasRejectedDocuments: boolean;
  hasPendingDocuments: boolean;
  hasInvalidDocumentData: boolean;
  blockers: string[];
}

/**
 * Authoritative document readiness assessment for Super Admin College Approval.
 *
 * Rules:
 * 1. Both mandatory categories (UNIVERSITY_AFFILIATION_CERTIFICATE and AUTHORIZED_SIGNATORY_ID) must be present.
 * 2. Every active uploaded document must have verificationStatus === 'ACCEPTED'.
 * 3. Any document with missing/invalid verification data (status, provenance, or version) fails closed.
 * 4. Any pending or rejected document blocks college approval.
 */
export function assessDocumentReadiness(
  documents: DocumentResponse[] = []
): DocumentReadinessAssessment {
  const docs = documents ?? [];
  let acceptedCount = 0;
  let pendingCount = 0;
  let rejectedCount = 0;
  let hasInvalidDocumentData = false;

  const presentCategories = new Set<DocumentCategory>();

  for (const doc of docs) {
    if (doc.documentCategory) {
      presentCategories.add(doc.documentCategory);
    }

    const isValidStatus =
      Boolean(doc.verificationStatus) &&
      VALID_VERIFICATION_STATUSES.includes(
        doc.verificationStatus as DocumentVerificationStatus
      );
    const isValidProvenance =
      Boolean(doc.verificationProvenance) &&
      VALID_VERIFICATION_PROVENANCES.includes(
        doc.verificationProvenance as DocumentVerificationProvenance
      );
    const isValidVersion =
      typeof doc.version === 'number' &&
      Number.isSafeInteger(doc.version) &&
      doc.version >= 0;

    if (!isValidStatus || !isValidProvenance || !isValidVersion) {
      hasInvalidDocumentData = true;
    }

    if (doc.verificationStatus === 'ACCEPTED') {
      acceptedCount++;
    } else if (doc.verificationStatus === 'REJECTED') {
      rejectedCount++;
    } else {
      pendingCount++;
    }
  }

  const missingMandatoryCategories = MANDATORY_DOCUMENT_CATEGORIES.filter(
    (cat) => !presentCategories.has(cat)
  );

  const hasMandatoryDocuments = missingMandatoryCategories.length === 0;
  const hasRejectedDocuments = rejectedCount > 0;
  const hasPendingDocuments = pendingCount > 0;

  const blockers: string[] = [];

  if (hasInvalidDocumentData) {
    blockers.push(
      'One or more documents contain invalid or unrecognized verification data.'
    );
  }

  if (missingMandatoryCategories.length > 0) {
    const missingNames = missingMandatoryCategories
      .map((cat) => REVIEW_DOCUMENT_CATEGORY_LABELS[cat] || cat)
      .join(', ');
    blockers.push(`Missing mandatory verification document(s): ${missingNames}.`);
  }

  if (hasRejectedDocuments) {
    blockers.push(
      `${rejectedCount} document(s) have been rejected. Corrections must be requested.`
    );
  }

  if (hasPendingDocuments) {
    blockers.push(`${pendingCount} document(s) are pending verification.`);
  }

  const isReadyForApproval =
    !hasInvalidDocumentData &&
    hasMandatoryDocuments &&
    !hasRejectedDocuments &&
    !hasPendingDocuments &&
    docs.length > 0 &&
    acceptedCount === docs.length;

  return {
    isReadyForApproval,
    totalDocuments: docs.length,
    acceptedCount,
    pendingCount,
    rejectedCount,
    missingMandatoryCategories,
    hasMandatoryDocuments,
    hasRejectedDocuments,
    hasPendingDocuments,
    hasInvalidDocumentData,
    blockers,
  };
}

interface ReviewDocumentListCardProps {
  collegeId?: number | null;
  documents?: DocumentResponse[];
  collegeApprovalStatus?: CollegeApprovalStatus;
  onRefresh?: () => void;
  onPrepareReplacement?: (item: import('./StructuredCorrectionBuilder').StructuredCorrectionDraftItem) => void;
}

type DocFilter = 'all' | 'mandatory' | 'additional';

export const ReviewDocumentListCard: React.FC<ReviewDocumentListCardProps> = ({
  collegeId,
  documents = [],
  collegeApprovalStatus = 'PENDING',
  onRefresh,
  onPrepareReplacement,
}) => {
  const docs = documents ?? [];
  const isCollegeIdValid = typeof collegeId === 'number' && collegeId > 0;
  const [filter, setFilter] = useState<DocFilter>('all');

  // Unified Preview & Review Modal state
  const [selectedDocForReview, setSelectedDocForReview] =
    useState<DocumentResponse | null>(null);
  const [isReviewModalOpen, setIsReviewModalOpen] = useState(false);

  // Fallback modal states
  const [selectedDocForDecision, setSelectedDocForDecision] =
    useState<DocumentResponse | null>(null);
  const [isDecisionModalOpen, setIsDecisionModalOpen] = useState(false);

  const handleOpenReviewModal = (doc: DocumentResponse) => {
    setSelectedDocForReview(doc);
    setIsReviewModalOpen(true);
  };

  const handleCloseReviewModal = () => {
    setIsReviewModalOpen(false);
    setSelectedDocForReview(null);
  };

  const handleCloseDecisionModal = () => {
    setIsDecisionModalOpen(false);
    setSelectedDocForDecision(null);
  };

  const isLifecycleFrozen = collegeApprovalStatus !== 'PENDING';
  const readiness = assessDocumentReadiness(docs);

  const mandatoryDocs = docs.filter((d) =>
    MANDATORY_DOCUMENT_CATEGORIES.includes(d.documentCategory)
  );
  const additionalDocs = docs.filter(
    (d) => !MANDATORY_DOCUMENT_CATEGORIES.includes(d.documentCategory)
  );

  const filteredDocs =
    filter === 'mandatory'
      ? mandatoryDocs
      : filter === 'additional'
        ? additionalDocs
        : docs;

  const reviewedCount = readiness.acceptedCount + readiness.rejectedCount;
  const verificationPercent =
    docs.length > 0 ? Math.round((reviewedCount / docs.length) * 100) : 0;

  const overallPill = isLifecycleFrozen
    ? {
      classes:
        'bg-amber-50 text-amber-800 border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800/70',
      label: `Decisions Frozen (${collegeApprovalStatus})`,
      icon: <Lock className="h-3.5 w-3.5" />,
    }
    : readiness.isReadyForApproval
      ? {
        classes:
          'bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800/70',
        label: 'All Documents Accepted',
        icon: <CheckCircle2 className="h-3.5 w-3.5" />,
      }
      : readiness.hasRejectedDocuments
        ? {
          classes:
            'bg-rose-50 text-rose-700 border-rose-200 dark:bg-rose-950/50 dark:text-rose-300 dark:border-rose-800/70',
          label: 'Rejected Docs Present',
          icon: <XCircle className="h-3.5 w-3.5" />,
        }
        : reviewedCount > 0
          ? {
            classes:
              'bg-amber-50 text-amber-800 border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800/70',
            label: 'Partially Reviewed',
            icon: <Clock className="h-3.5 w-3.5" />,
          }
          : {
            classes:
              'bg-blue-50 text-blue-700 border-blue-200 dark:bg-blue-950/50 dark:text-blue-300 dark:border-blue-800/70',
            label: 'Pending Verification',
            icon: <Clock className="h-3.5 w-3.5" />,
          };

  const renderIntegrityMeta = (doc: DocumentResponse) => {
    const hasValidVersion =
      typeof doc.version === 'number' &&
      Number.isSafeInteger(doc.version) &&
      doc.version >= 0;
    const hasInvalidStatus =
      !doc.verificationStatus ||
      !VALID_VERIFICATION_STATUSES.includes(
        doc.verificationStatus as DocumentVerificationStatus
      );
    const hasInvalidProvenance =
      !doc.verificationProvenance ||
      !VALID_VERIFICATION_PROVENANCES.includes(
        doc.verificationProvenance as DocumentVerificationProvenance
      );
    return !hasValidVersion || hasInvalidStatus || hasInvalidProvenance;
  };

  return (
    <div className="rounded-2xl border border-line bg-surface p-5 sm:p-6 shadow-sm space-y-5">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-start justify-between gap-3">
        <div className="flex items-start gap-3">
          <div className="h-9 w-9 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0 mt-0.5">
            <FileText className="h-5 w-5" />
          </div>
          <div>
            <h3 className="text-base font-bold text-content-primary">
              Document Review &amp; Verification
            </h3>
            <p className="text-xs text-content-secondary mt-0.5 leading-relaxed">
              Review submitted documents, verify their authenticity and completeness, and use the decision bar above to take the final application decision.
            </p>
          </div>
        </div>

        <span
          className={`inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold border shrink-0 self-start ${overallPill.classes}`}
        >
          {overallPill.icon}
          {overallPill.label}
        </span>
      </div>

      {/* Filter Tabs + Verification Progress */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-3 pb-3 border-b border-line">
        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => setFilter('all')}
            className={`px-3 py-1.5 rounded-lg text-xs font-semibold border transition-colors ${filter === 'all'
                ? 'bg-primary text-white border-primary'
                : 'bg-surface text-content-secondary border-line hover:text-content-primary hover:bg-subtle'
              }`}
          >
            All Documents ({docs.length})
          </button>
          <button
            type="button"
            onClick={() => setFilter('mandatory')}
            className={`px-3 py-1.5 rounded-lg text-xs font-semibold border transition-colors ${filter === 'mandatory'
                ? 'bg-primary text-white border-primary'
                : 'bg-surface text-content-secondary border-line hover:text-content-primary hover:bg-subtle'
              }`}
          >
            Mandatory ({mandatoryDocs.length})
          </button>
          {additionalDocs.length > 0 && (
            <button
              type="button"
              onClick={() => setFilter('additional')}
              className={`px-3 py-1.5 rounded-lg text-xs font-semibold border transition-colors ${filter === 'additional'
                  ? 'bg-primary text-white border-primary'
                  : 'bg-surface text-content-secondary border-line hover:text-content-primary hover:bg-subtle'
                }`}
            >
              Additional ({additionalDocs.length})
            </button>
          )}
        </div>

        <div className="flex items-center gap-3 text-xs">
          <span className="text-content-secondary">
            Verification:{' '}
            <span className="font-semibold text-content-primary">
              {reviewedCount} of {docs.length} reviewed ({verificationPercent}%)
            </span>
          </span>
          <div className="w-24 h-2 rounded-full bg-subtle overflow-hidden">
            <div
              className="h-full rounded-full bg-primary transition-all duration-300"
              style={{ width: `${verificationPercent}%` }}
            />
          </div>
        </div>
      </div>

      {/* Documents Table / Empty State */}
      {filteredDocs.length === 0 ? (
        <div className="text-center py-10 text-content-secondary text-sm border border-dashed border-line rounded-xl bg-subtle/30">
          No verification documents currently attached in this view.
        </div>
      ) : (
        <>
          {/* Desktop Table (xl+ where lg:col-span-8 has sufficient width without horizontal overflow) */}
          <div className="hidden xl:block overflow-x-auto">
            <table className="w-full min-w-[640px] table-fixed text-left border-collapse text-xs">
              <thead>
                <tr className="border-b border-line text-content-secondary">
                  <th className="w-[33%] py-2.5 pr-3 font-semibold">
                    Document Category
                  </th>
                  <th className="w-[14%] py-2.5 px-2.5 font-semibold">
                    Requirement
                  </th>
                  <th className="w-[21%] py-2.5 px-2.5 font-semibold">
                    Submitted Document
                  </th>
                  <th className="w-[18%] py-2.5 px-2.5 font-semibold">
                    Status
                  </th>
                  <th className="w-[14%] py-2.5 pl-2.5 font-semibold text-right">
                    Action
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-line">
                {filteredDocs.map((doc) => {
                  const isMandatory = MANDATORY_DOCUMENT_CATEGORIES.includes(
                    doc.documentCategory
                  );
                  const hasIntegrityIssue = renderIntegrityMeta(doc);
                  const uploadedDate = new Date(doc.createdAt).toLocaleString(
                    undefined,
                    {
                      day: '2-digit',
                      month: 'short',
                      hour: '2-digit',
                      minute: '2-digit',
                    }
                  );

                  return (
                    <tr key={doc.id} className="align-middle hover:bg-subtle/30">
                      {/* Category */}
                      <td className="py-3.5 pr-4">
                        <div className="flex items-start gap-2.5 min-w-0">
                          <div className="h-8 w-8 rounded-lg bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0 mt-0.5">
                            <FileText className="h-4 w-4" />
                          </div>
                          <div className="min-w-0 flex-1 space-y-0.5">
                            <p className="font-semibold text-content-primary leading-snug">
                              {REVIEW_DOCUMENT_CATEGORY_LABELS[
                                doc.documentCategory
                              ] || doc.documentCategory}
                            </p>
                            <p className="text-[11px] text-content-secondary leading-snug">
                              {CATEGORY_DESCRIPTIONS[doc.documentCategory]}
                            </p>
                            {doc.replacesDocumentId != null && (
                              <span className="inline-flex items-center gap-1 text-[10px] font-medium text-amber-700 dark:text-amber-300 bg-amber-50 dark:bg-amber-950/50 border border-amber-200 dark:border-amber-800/70 px-1.5 py-0.5 rounded mt-0.5">
                                <AlertTriangle className="h-3 w-3" />
                                Replaces #{doc.replacesDocumentId}
                              </span>
                            )}
                          </div>
                        </div>
                      </td>

                      {/* Requirement */}
                      <td className="py-3.5 px-3">
                        <span
                          className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-[11px] font-semibold border whitespace-nowrap ${isMandatory
                              ? 'bg-rose-50 text-rose-700 border-rose-200 dark:bg-rose-950/50 dark:text-rose-300 dark:border-rose-800/70'
                              : 'bg-blue-50 text-blue-700 border-blue-200 dark:bg-blue-950/50 dark:text-blue-300 dark:border-blue-800/70'
                            }`}
                        >
                          {isMandatory ? 'Mandatory' : 'Additional'}
                        </span>
                      </td>

                      {/* Submitted Document */}
                      <td className="py-3.5 px-3 min-w-0">
                        <div className="space-y-0.5 min-w-0">
                          <p
                            className="font-medium text-content-primary truncate"
                            title={doc.originalFilename}
                          >
                            {doc.originalFilename}
                          </p>
                          <p className="text-[11px] text-content-secondary truncate">
                            {formatBytes(doc.fileSizeBytes)} · {uploadedDate}
                          </p>
                          {doc.verificationStatus === 'REJECTED' &&
                            doc.rejectionReason && (
                              <p
                                className="text-[11px] text-rose-600 dark:text-rose-400 truncate"
                                title={doc.rejectionReason}
                              >
                                Reason: {doc.rejectionReason}
                              </p>
                            )}
                        </div>
                      </td>

                      {/* Verification Status */}
                      <td className="py-3.5 px-3">
                        <div className="flex flex-col gap-1 items-start">
                          <DocumentStatusBadge status={doc.verificationStatus} />
                          {hasIntegrityIssue && (
                            <span className="text-[10px] text-rose-600 dark:text-rose-400 font-medium">
                              Integrity lockout
                            </span>
                          )}
                        </div>
                      </td>

                      {/* Action (Single clean Review CTA; History moved inside B3 dialog) */}
                      <td className="py-3.5 pl-3 text-right">
                        <Button
                          type="button"
                          variant="outline"
                          size="sm"
                          onClick={() => handleOpenReviewModal(doc)}
                          aria-label={`Review ${doc.originalFilename}`}
                          className="h-8 px-3 text-xs font-semibold text-primary border-primary/40 hover:bg-blue-50 dark:hover:bg-blue-950/40 whitespace-nowrap"
                        >
                          Review
                          <ArrowRight className="h-3.5 w-3.5 ml-1" />
                        </Button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>

          {/* Responsive Document Cards (< xl viewports where table would be constrained) */}
          <div className="xl:hidden space-y-3">
            {filteredDocs.map((doc) => {
              const isMandatory = MANDATORY_DOCUMENT_CATEGORIES.includes(
                doc.documentCategory
              );
              const uploadedDate = new Date(doc.createdAt).toLocaleString(
                undefined,
                {
                  day: '2-digit',
                  month: 'short',
                  hour: '2-digit',
                  minute: '2-digit',
                }
              );

              return (
                <div
                  key={doc.id}
                  className="rounded-xl border border-line bg-subtle/30 p-4 space-y-3 text-xs"
                >
                  <div className="flex items-start justify-between gap-3">
                    <div className="flex items-start gap-2.5 min-w-0">
                      <div className="h-8 w-8 rounded-lg bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0 mt-0.5">
                        <FileText className="h-4 w-4" />
                      </div>
                      <div className="min-w-0 space-y-0.5">
                        <p className="font-semibold text-content-primary leading-snug">
                          {REVIEW_DOCUMENT_CATEGORY_LABELS[doc.documentCategory] ||
                            doc.documentCategory}
                        </p>
                        <p className="text-[11px] text-content-secondary">
                          {CATEGORY_DESCRIPTIONS[doc.documentCategory]}
                        </p>
                      </div>
                    </div>
                    <span
                      className={`inline-flex items-center px-2 py-0.5 rounded-full text-[10px] font-semibold border shrink-0 ${isMandatory
                          ? 'bg-rose-50 text-rose-700 border-rose-200 dark:bg-rose-950/50 dark:text-rose-300 dark:border-rose-800/70'
                          : 'bg-blue-50 text-blue-700 border-blue-200 dark:bg-blue-950/50 dark:text-blue-300 dark:border-blue-800/70'
                        }`}
                    >
                      {isMandatory ? 'Mandatory' : 'Additional'}
                    </span>
                  </div>

                  <div className="rounded-lg border border-line/70 bg-surface/60 px-3 py-2 space-y-1">
                    <p
                      className="font-medium text-content-primary break-all"
                      title={doc.originalFilename}
                    >
                      {doc.originalFilename}
                    </p>
                    <p className="text-[11px] text-content-secondary">
                      {formatBytes(doc.fileSizeBytes)} · {uploadedDate}
                    </p>
                    {doc.verificationStatus === 'REJECTED' &&
                      doc.rejectionReason && (
                        <p className="text-[11px] text-rose-600 dark:text-rose-400">
                          Reason: {doc.rejectionReason}
                        </p>
                      )}
                  </div>

                  <div className="flex flex-wrap items-center justify-between gap-2 pt-1">
                    <DocumentStatusBadge status={doc.verificationStatus} />
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      onClick={() => handleOpenReviewModal(doc)}
                      className="h-8 px-3 text-xs font-semibold text-primary"
                    >
                      Review Document
                      <ArrowRight className="h-3.5 w-3.5 ml-1" />
                    </Button>
                  </div>
                </div>
              );
            })}
          </div>
        </>
      )}

      {/* Document Verification vs. Final Decision Info Callout */}
      <div className="rounded-xl border border-blue-200/80 dark:border-blue-800/60 bg-blue-50/70 dark:bg-blue-950/30 p-4 flex items-start gap-3 text-xs">
        <Info className="h-4 w-4 text-primary shrink-0 mt-0.5" />
        <div className="space-y-0.5">
          <p className="font-semibold text-content-primary">
            Document Verification vs. Final Decision
          </p>
          <p className="text-content-secondary leading-relaxed">
            Document verification checks the authenticity and completeness of individual documents. The final application decision (Approve / Request Corrections / Reject) is a separate step that considers the overall application, including institutional information and all required documents.
          </p>
        </div>
      </div>

      {/* Document Review Decision (Reject) Modal */}
      <DocumentReviewDecisionModal
        isOpen={isDecisionModalOpen}
        onClose={handleCloseDecisionModal}
        collegeId={isCollegeIdValid ? (collegeId as number) : 0}
        document={selectedDocForDecision}
        onDecisionSuccess={() => {
          if (onRefresh) onRefresh();
        }}
        onStaleConflict={() => {
          if (onRefresh) onRefresh();
        }}
      />

      {/* Unified Document Preview & Review Workspace (B3) */}
      <DocumentPreviewReviewModal
        isOpen={isReviewModalOpen}
        onClose={handleCloseReviewModal}
        collegeId={isCollegeIdValid ? (collegeId as number) : 0}
        document={selectedDocForReview}
        collegeApprovalStatus={collegeApprovalStatus}
        totalDocuments={docs.length}
        reviewedDocumentsCount={reviewedCount}
        onDecisionSuccess={() => {
          if (onRefresh) onRefresh();
        }}
        onStaleConflict={() => {
          if (onRefresh) onRefresh();
        }}
        onPrepareReplacement={onPrepareReplacement}
      />
    </div>
  );
};
