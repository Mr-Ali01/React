import React from 'react';
import {
  AlertCircle,
  AlertTriangle,
  CheckCircle2,
  Info,
  XCircle,
} from 'lucide-react';
import { Button } from '@/components/ui/Button';
import { Alert } from '@/components/ui/Alert';
import {
  assessDocumentReadiness,
  REVIEW_DOCUMENT_CATEGORY_LABELS,
} from './ReviewDocumentListCard';
import type {
  CollegeReviewSummaryResponse,
  DocumentResponse,
  ReviewDecisionAction,
} from '@/types';

interface ReviewDecisionPanelProps {
  college: CollegeReviewSummaryResponse;
  documents?: DocumentResponse[];
  onOpenModal: (action: ReviewDecisionAction) => void;
  disabled?: boolean;
}

export const ReviewDecisionPanel: React.FC<ReviewDecisionPanelProps> = ({
  college,
  documents,
  onOpenModal,
  disabled = false,
}) => {
  const isPending = college.approvalStatus === 'PENDING';
  const isActionCeilingReached = college.actionRequiredCount >= 10;
  const isFinalRevision = college.resubmissionCount >= 3;
  const hasValidVersion =
    typeof college.concurrencyVersion === 'number' &&
    Number.isSafeInteger(college.concurrencyVersion) &&
    college.concurrencyVersion >= 0;

  const hasDocumentsProp = documents !== undefined;
  const readiness = hasDocumentsProp ? assessDocumentReadiness(documents) : null;
  const isBlockedByReadiness =
    readiness !== null && !readiness.isReadyForApproval;

  return (
    <div className="space-y-4">
      {/* Prominent Final Application Decision Bar */}
      <div className="rounded-2xl border border-blue-200/90 dark:border-blue-800/60 bg-gradient-to-r from-blue-50/85 via-surface to-surface dark:from-blue-950/35 dark:via-surface dark:to-surface p-4 sm:p-5 shadow-sm">
        <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4">
          <div className="flex items-start gap-3 min-w-0">
            <div className="h-9 w-9 rounded-full bg-blue-100 dark:bg-blue-900/60 text-primary flex items-center justify-center shrink-0 mt-0.5">
              <Info className="h-5 w-5" />
            </div>
            <div className="space-y-0.5">
              <h2 className="text-sm sm:text-base font-bold text-content-primary">
                Final Application Decision
              </h2>
              <p className="text-xs text-content-secondary leading-relaxed">
                This decision (Approve / Request Corrections / Reject) applies to the entire college application and is separate from the verification status of individual documents.
                {hasValidVersion
                  ? ` Lock version #${college.concurrencyVersion}.`
                  : ''}
              </p>
            </div>
          </div>

          {!isPending ? (
            <div className="inline-flex items-center gap-2 text-xs font-medium text-amber-800 dark:text-amber-300 bg-amber-50 dark:bg-amber-950/50 px-3.5 py-2 rounded-xl border border-amber-200 dark:border-amber-800/70 shrink-0">
              <Info className="h-4 w-4 shrink-0" />
              <span>
                Application is {college.approvalStatus}. Decisions apply only to PENDING applications.
              </span>
            </div>
          ) : !hasValidVersion ? (
            <div className="inline-flex items-center gap-2 text-xs font-medium text-rose-700 dark:text-rose-300 bg-rose-50 dark:bg-rose-950/50 px-3.5 py-2 rounded-xl border border-rose-200 dark:border-rose-800/70 shrink-0">
              <AlertCircle className="h-4 w-4 shrink-0" />
              <span>
                Concurrency version unavailable. Decisions locked.
              </span>
            </div>
          ) : (
            <div className="flex flex-wrap items-center gap-2.5 shrink-0">
              <Button
                type="button"
                variant="primary"
                size="sm"
                className="bg-emerald-600 hover:bg-emerald-700 text-white inline-flex items-center gap-1.5 text-xs sm:text-sm font-semibold px-4 py-2"
                onClick={() => onOpenModal('APPROVE')}
                disabled={
                  disabled || !hasValidVersion || isBlockedByReadiness
                }
                title={
                  isBlockedByReadiness && readiness
                    ? readiness.blockers.join(' ')
                    : 'Approve this college registration'
                }
              >
                <CheckCircle2 className="h-4 w-4" />
                Approve
              </Button>

              <Button
                type="button"
                variant="outline"
                size="sm"
                className="border-amber-300 dark:border-amber-700 bg-amber-50/70 dark:bg-amber-950/40 text-amber-800 dark:text-amber-300 hover:bg-amber-100 dark:hover:bg-amber-950/60 inline-flex items-center gap-1.5 text-xs sm:text-sm font-semibold px-3.5 py-2"
                onClick={() => onOpenModal('REQUEST_ACTION')}
                disabled={disabled || isActionCeilingReached || !hasValidVersion}
                title={
                  isActionCeilingReached
                    ? 'Action request ceiling reached (10 max)'
                    : 'Request corrections from College Owner'
                }
              >
                <AlertTriangle className="h-4 w-4" />
                Request Corrections
              </Button>

              <Button
                type="button"
                variant="outline"
                size="sm"
                className="border-rose-300 dark:border-rose-800 bg-rose-50/70 dark:bg-rose-950/40 text-rose-700 dark:text-rose-300 hover:bg-rose-100 dark:hover:bg-rose-950/60 inline-flex items-center gap-1.5 text-xs sm:text-sm font-semibold px-3.5 py-2"
                onClick={() => onOpenModal('REJECT')}
                disabled={disabled || !hasValidVersion}
                title={
                  isFinalRevision
                    ? 'Permanently reject this application (maximum resubmission cycles reached)'
                    : 'Reject this application revision'
                }
              >
                <XCircle className="h-4 w-4" />
                Reject
              </Button>
            </div>
          )}
        </div>
      </div>

      {/* Proactive Document Readiness Status Callout */}
      {isPending && readiness && !readiness.isReadyForApproval && (
        <div>
          {readiness.hasInvalidDocumentData ? (
            <Alert variant="error" title="Data Integrity Warning">
              One or more documents contain invalid or unrecognized verification data. College approval is blocked.
            </Alert>
          ) : readiness.missingMandatoryCategories.length > 0 ? (
            <Alert variant="warning" title="Mandatory Documents Missing">
              Missing required document(s):{' '}
              {readiness.missingMandatoryCategories
                .map((cat) => REVIEW_DOCUMENT_CATEGORY_LABELS[cat] || cat)
                .join(', ')}
              . College approval is blocked until all mandatory documents are provided and accepted.
            </Alert>
          ) : readiness.hasRejectedDocuments ? (
            <Alert variant="error" title="Rejected Documents Present">
              {readiness.rejectedCount} document(s) have been rejected. Request corrections from the College Owner before this application can be approved.
            </Alert>
          ) : readiness.hasPendingDocuments ? (
            <Alert variant="info" title="Document Verification Required">
              {readiness.pendingCount} document(s) are awaiting verification. All active documents must be accepted before Approve is enabled.
            </Alert>
          ) : null}
        </div>
      )}
    </div>
  );
};
