import React, { useCallback, useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import {
  AlertCircle,
  AlertTriangle,
  ArrowRight,
  Building2,
  Lock,
  ShieldCheck,
  X,
  XCircle,
} from 'lucide-react';
import { Button } from '@/components/ui/Button';
import { Textarea } from '@/components/ui/Textarea';
import { Alert } from '@/components/ui/Alert';
import { useRecordDecision } from '@/hooks/useCollegeReview';
import { reviewDecisionSchema } from '@/schemas/reviewSchema';
import { isApiError } from '@/services/api';
import type {
  CollegeReviewSummaryResponse,
  DocumentResponse,
  ReviewDecisionAction,
  ReviewDecisionFormValues,
  ReviewDecisionRequest,
  ReviewDecisionResponse,
  StructuredCorrectionPayload,
} from '@/types';
import {
  StructuredCorrectionBuilder,
  type StructuredCorrectionDraftItem,
} from './StructuredCorrectionBuilder';

interface ReviewDecisionModalProps {
  isOpen: boolean;
  onClose: () => void;
  action: ReviewDecisionAction | null;
  college: CollegeReviewSummaryResponse;
  documents?: DocumentResponse[];
  currentProfile?: {
    [K in keyof import('@/types').CollegeProfileResponse]?:
      | import('@/types').CollegeProfileResponse[K]
      | null;
  } | null;
  initialCorrectionItems?: StructuredCorrectionDraftItem[];
  onCorrectionItemsChange?: (items: StructuredCorrectionDraftItem[]) => void;
  onDecisionSuccess: (response: ReviewDecisionResponse) => void;
  onStaleConflict: () => void;
}

export const ReviewDecisionModal: React.FC<ReviewDecisionModalProps> = ({
  isOpen,
  onClose,
  action,
  college,
  documents = [],
  currentProfile = null,
  initialCorrectionItems,
  onCorrectionItemsChange,
  onDecisionSuccess,
  onStaleConflict,
}) => {
  const [correctionItems, setCorrectionItems] = useState<
    StructuredCorrectionDraftItem[]
  >([]);
  const [correctionValidation, setCorrectionValidation] = useState<
    string | null
  >(null);
  const [serverError, setServerError] = useState<string | null>(null);

  const targetCollegeId = (college.id ?? college.collegeId ?? 0) as number;
  const { mutateAsync: recordDecision, isPending } =
    useRecordDecision(targetCollegeId);

  const hasValidVersion =
    typeof college.concurrencyVersion === 'number' &&
    Number.isSafeInteger(college.concurrencyVersion) &&
    college.concurrencyVersion >= 0;

  const {
    register,
    handleSubmit,
    reset,
    watch,
    formState: { errors },
  } = useForm<ReviewDecisionFormValues>({
    resolver: zodResolver(reviewDecisionSchema),
    mode: 'onTouched',
    defaultValues: {
      action: action || 'APPROVE',
      expectedVersion: college.concurrencyVersion ?? 0,
      notes: '',
      rejectionReason: '',
    },
  });

  useEffect(() => {
    if (action && isOpen) {
      reset({
        action,
        expectedVersion: college.concurrencyVersion ?? 0,
        notes: '',
        rejectionReason: '',
      });
      setServerError(null);
      setCorrectionValidation(null);
      if (initialCorrectionItems) {
        setCorrectionItems(initialCorrectionItems);
      }
    }
  }, [action, isOpen, college.concurrencyVersion, initialCorrectionItems, reset]);

  const handleKeyDown = useCallback(
    (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !isPending) {
        onClose();
      }
    },
    [onClose, isPending]
  );

  useEffect(() => {
    if (isOpen) {
      window.document.body.style.overflow = 'hidden';
      window.addEventListener('keydown', handleKeyDown);
    } else {
      window.document.body.style.overflow = 'unset';
    }
    return () => {
      window.document.body.style.overflow = 'unset';
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [isOpen, handleKeyDown]);

  if (!isOpen || !action) return null;

  const notesVal = watch('notes') || '';
  const rejectionVal = watch('rejectionReason') || '';
  const isFinalRevision = college.resubmissionCount >= 3;
  const collegeName =
    college.legalName || college.name || 'College Application';
  const collegeCode = college.collegeCode || college.code || '—';

  const handleCorrectionsUpdate = (next: StructuredCorrectionDraftItem[]) => {
    setCorrectionItems(next);
    if (correctionValidation) setCorrectionValidation(null);
    if (onCorrectionItemsChange) onCorrectionItemsChange(next);
  };

  const getModalHeading = () => {
    switch (action) {
      case 'APPROVE':
        return 'Approve College Registration';
      case 'REQUEST_ACTION':
        return 'Request Corrections';
      case 'REJECT':
        return isFinalRevision
          ? 'Reject Application (Permanent)'
          : 'Reject College Application';
    }
  };

  const onSubmit = async (values: ReviewDecisionFormValues) => {
    try {
      setServerError(null);
      setCorrectionValidation(null);

      if (!hasValidVersion || college.concurrencyVersion == null) {
        setServerError(
          'Cannot submit review decision: authoritative concurrency version is missing or invalid.'
        );
        return;
      }

      let correctionPayloads: StructuredCorrectionPayload[] | undefined;
      if (values.action === 'REQUEST_ACTION') {
        if (correctionItems.length === 0) {
          setCorrectionValidation(
            'At least one structured correction item is required before sending an Action Request.'
          );
          return;
        }
        const invalidItem = correctionItems.find(
          (item) =>
            item.reason.trim().length < 5 ||
            item.instructions.trim().length < 5 ||
            (item.targetType === 'INFO_ISSUE' && !item.targetSectionOrField) ||
            (item.targetType === 'DOCUMENT_ISSUE' && !item.targetDocumentId) ||
            (item.targetType === 'ADDITIONAL_DOCUMENT' &&
              !item.targetDocumentCategory)
        );
        if (invalidItem) {
          setCorrectionValidation(
            'Each structured correction item requires a valid target, reason (min 5 characters), and instructions (min 5 characters).'
          );
          return;
        }

        correctionPayloads = correctionItems.map((item) => ({
          targetType: item.targetType,
          targetSectionOrField:
            item.targetType === 'INFO_ISSUE'
              ? item.targetSectionOrField ?? null
              : null,
          targetDocumentId:
            item.targetType === 'DOCUMENT_ISSUE'
              ? item.targetDocumentId ?? null
              : null,
          targetDocumentCategory:
            item.targetType === 'DOCUMENT_ISSUE' ||
            item.targetType === 'ADDITIONAL_DOCUMENT'
              ? item.targetDocumentCategory ?? null
              : null,
          reason: item.reason.trim(),
          instructions: item.instructions.trim(),
          clarificationAllowed:
            item.targetType === 'INFO_ISSUE'
              ? Boolean(item.clarificationAllowed)
              : false,
        }));
      }

      const payload: ReviewDecisionRequest = {
        action: values.action,
        notes: values.notes?.trim() ? values.notes.trim() : null,
        rejectionReason: values.rejectionReason?.trim()
          ? values.rejectionReason.trim()
          : null,
        expectedVersion: college.concurrencyVersion,
        ...(correctionPayloads ? { correctionRequests: correctionPayloads } : {}),
      };

      const result = await recordDecision(payload);
      if (onCorrectionItemsChange) onCorrectionItemsChange([]);
      onClose();
      onDecisionSuccess(result);
    } catch (err: unknown) {
      if (isApiError(err)) {
        if (err.errorCode === 'STALE_APPLICATION_VERSION') {
          onClose();
          onStaleConflict();
          return;
        }
        if (err.errorCode === 'APPLICATION_NOT_AWAITING_REVIEW') {
          setServerError(
            'This application is no longer awaiting review. Please return to the review queue.'
          );
          return;
        }
        if (err.errorCode === 'REQUIRED_DOCUMENTS_MISSING') {
          setServerError(
            'Cannot approve college registration: One or more mandatory verification documents are missing.'
          );
          return;
        }
        if (err.errorCode === 'DOCUMENTS_REJECTED') {
          setServerError(
            'Cannot approve college registration: One or more active verification documents have been rejected. Please request corrections from the college.'
          );
          return;
        }
        if (err.errorCode === 'DOCUMENTS_NOT_VERIFIED') {
          setServerError(
            'Cannot approve college registration: All active verification documents must be verified and accepted before approving the institution.'
          );
          return;
        }
        setServerError(
          err.message || 'An error occurred while submitting review decision.'
        );
        return;
      }
      setServerError('An unexpected error occurred. Please try again.');
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 h-dvh w-screen overflow-hidden flex items-center justify-center p-3 sm:p-6"
      role="dialog"
      aria-modal="true"
      aria-label={getModalHeading()}
    >
      {/* Full-Viewport Backdrop */}
      <div
        className="fixed inset-0 bg-slate-900/60 backdrop-blur-sm transition-opacity"
        aria-hidden="true"
        onClick={() => {
          if (!isPending) onClose();
        }}
      />

      {/* Viewport-Contained Modal Shell */}
      <div className="relative z-10 w-full max-w-4xl max-h-[calc(100dvh-1.5rem)] sm:max-h-[calc(100dvh-3rem)] flex flex-col overflow-hidden rounded-2xl border border-line bg-surface shadow-2xl text-left">
        {/* Sticky Header */}
        <div className="shrink-0 px-5 sm:px-6 py-4 border-b border-line flex items-center justify-between gap-3 bg-surface">
          <div className="flex items-center gap-3 min-w-0">
            <div className="h-10 w-10 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
              <Building2 className="h-5 w-5" />
            </div>
            <div className="min-w-0">
              <h2 className="text-base sm:text-lg font-bold text-content-primary tracking-tight">
                {getModalHeading()}
              </h2>
              <p className="text-xs text-content-secondary truncate">
                {collegeName} ({collegeCode}) — Revision v
                {college.versionNumber ?? 1}
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={onClose}
            disabled={isPending}
            aria-label="Close modal"
            className="h-8 w-8 rounded-lg border border-line bg-surface text-content-secondary hover:text-content-primary hover:bg-subtle flex items-center justify-center transition-colors shrink-0"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        {/* Scrollable Form Body */}
        <form
          id="b4-review-decision-form"
          onSubmit={handleSubmit(onSubmit)}
          noValidate
          className="flex-1 min-h-0 overflow-y-auto px-5 sm:px-6 py-5 space-y-5"
        >
          {!hasValidVersion && (
            <Alert variant="error" title="Concurrency Version Unavailable">
              Authoritative concurrency version is missing or invalid. Decisions cannot be submitted.
            </Alert>
          )}

          {serverError && (
            <Alert variant="error" title="Submission Error">
              {serverError}
            </Alert>
          )}

          {/* Action-Specific Warning / Guidance Callout */}
          {action === 'APPROVE' && (
            <div className="rounded-xl border border-emerald-200 dark:border-emerald-800/60 bg-emerald-50/80 dark:bg-emerald-950/35 p-4 flex items-start gap-3 text-emerald-950 dark:text-emerald-200 text-xs sm:text-sm">
              <ShieldCheck className="h-5 w-5 text-emerald-600 dark:text-emerald-400 mt-0.5 shrink-0" />
              <div className="space-y-1">
                <p className="font-semibold">Approval Confirmation</p>
                <p className="text-xs leading-relaxed opacity-90">
                  Approving this application marks the college status as{' '}
                  <strong>APPROVED</strong> and activates the institution workspace.
                </p>
              </div>
            </div>
          )}

          {action === 'REQUEST_ACTION' && (
            <div className="rounded-xl border border-rose-200/80 dark:border-rose-800/60 bg-rose-50/70 dark:bg-rose-950/30 p-4 flex items-start gap-3 text-xs sm:text-sm">
              <AlertTriangle className="h-5 w-5 text-rose-600 dark:text-rose-400 mt-0.5 shrink-0" />
              <div className="space-y-1">
                <p className="font-semibold text-content-primary">
                  This will send the application back as{' '}
                  <span className="inline-flex items-center px-1.5 py-0.5 rounded bg-rose-100 dark:bg-rose-900/60 text-rose-700 dark:text-rose-200 font-mono text-[11px]">
                    ACTION_REQUIRED
                  </span>{' '}
                  and consume one action-required cycle ({college.actionRequiredCount + 1} of 10).
                </p>
                <p className="text-xs text-content-secondary leading-relaxed">
                  The College Owner will be notified with the structured corrections below and must submit revision v
                  {(college.versionNumber ?? 1) + 1} for review.
                </p>
              </div>
            </div>
          )}

          {action === 'REJECT' && (
            <div
              className={`rounded-xl border p-4 flex items-start gap-3 text-xs sm:text-sm ${
                isFinalRevision
                  ? 'border-rose-300 dark:border-rose-800 bg-rose-50/85 dark:bg-rose-950/40 text-rose-950 dark:text-rose-200'
                  : 'border-amber-200 dark:border-amber-800/60 bg-amber-50/80 dark:bg-amber-950/35 text-amber-950 dark:text-amber-200'
              }`}
            >
              {isFinalRevision ? (
                <XCircle className="h-5 w-5 text-rose-600 dark:text-rose-400 mt-0.5 shrink-0" />
              ) : (
                <AlertCircle className="h-5 w-5 text-amber-600 dark:text-amber-400 mt-0.5 shrink-0" />
              )}
              <div className="space-y-1">
                <p className="font-semibold">
                  {isFinalRevision
                    ? 'Permanent Rejection Warning'
                    : 'Rejection Notice'}
                </p>
                <p className="text-xs leading-relaxed opacity-90">
                  {isFinalRevision
                    ? 'This application has reached the ceiling of 3 correction revisions. Rejecting this revision triggers PERMANENT REJECTION.'
                    : `Rejecting this application transitions status to REJECTED. The College Owner may start a correction draft (${college.resubmissionCount + 1} of 3 rejection cycles used).`}
                </p>
              </div>
            </div>
          )}

          {/* Version Lock (Concurrency Control) */}
          <div className="rounded-xl border border-line bg-subtle/50 px-4 py-3 flex flex-col sm:flex-row sm:items-center justify-between gap-2 text-xs">
            <div className="flex items-center gap-2.5">
              <Lock className="h-4 w-4 text-primary shrink-0" />
              <div>
                <p className="font-semibold text-content-primary">
                  Version Lock (Concurrency Control)
                </p>
                <p className="text-[11px] text-content-secondary">
                  Decision is bound to the currently reviewed application version.
                </p>
              </div>
            </div>
            <div className="flex items-center gap-2 font-mono shrink-0">
              <span className="px-2.5 py-1 rounded-md bg-surface border border-line text-content-primary font-semibold">
                Version #{college.concurrencyVersion ?? '—'}
              </span>
              <span className="px-2.5 py-1 rounded-md bg-blue-50 dark:bg-blue-950/50 border border-blue-200 dark:border-blue-800/70 text-primary font-semibold">
                Rev v{college.versionNumber ?? 1}
              </span>
            </div>
          </div>

          {/* Structured Corrections Builder for REQUEST_ACTION */}
          {action === 'REQUEST_ACTION' && (
            <StructuredCorrectionBuilder
              items={correctionItems}
              onChange={handleCorrectionsUpdate}
              documents={documents}
              currentProfile={currentProfile}
              validationError={correctionValidation}
            />
          )}

          {/* REJECTION REASON (Required for REJECT) */}
          {action === 'REJECT' && (
            <div className="space-y-1">
              <Textarea
                label="Rejection Reason"
                required
                rows={4}
                maxLength={2000}
                placeholder="State clear, constructive reasons explaining why the application is being rejected (minimum 10 characters)..."
                error={errors.rejectionReason?.message}
                {...register('rejectionReason')}
              />
              <div className="flex justify-between text-[11px] text-content-secondary px-1">
                <span>Minimum 10 characters</span>
                <span className="font-mono">{rejectionVal.length} / 2000</span>
              </div>
            </div>
          )}

          {/* Additional General Instructions / Optional Notes */}
          <div className="space-y-1">
            <Textarea
              label={
                action === 'REQUEST_ACTION'
                  ? 'Additional General Instructions (Optional)'
                  : 'Review Notes (Optional)'
              }
              rows={3}
              maxLength={2000}
              placeholder={
                action === 'REQUEST_ACTION'
                  ? 'Provide any overall instructions or context for the College Owner (optional)...'
                  : 'Optional notes recorded in the permanent institutional audit history...'
              }
              error={errors.notes?.message}
              {...register('notes')}
            />
            <div className="flex justify-between text-[11px] text-content-secondary px-1">
              <span>
                {action === 'REQUEST_ACTION'
                  ? 'Optional application-level notes (structured corrections above are required)'
                  : 'Optional internal notes'}
              </span>
              <span className="font-mono">{notesVal.length} / 2000</span>
            </div>
          </div>
        </form>

        {/* Dedicated Sticky Action Footer */}
        <div className="shrink-0 px-5 sm:px-6 py-3.5 border-t border-line bg-subtle/40 flex flex-wrap items-center justify-between gap-3">
          <span className="text-xs text-content-secondary">
            {action === 'REQUEST_ACTION'
              ? `${
                  correctionItems.filter(
                    (i) =>
                      i.reason.trim().length >= 5 &&
                      i.instructions.trim().length >= 5
                  ).length
                } of ${correctionItems.length} structured ${
                  correctionItems.length === 1 ? 'correction' : 'corrections'
                } valid`
              : `Revision v${college.versionNumber ?? 1}`}
          </span>

          <div className="flex items-center gap-2.5">
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={onClose}
              disabled={isPending}
            >
              Cancel
            </Button>
            <Button
              type="submit"
              form="b4-review-decision-form"
              variant={action === 'REJECT' ? 'danger' : 'primary'}
              size="sm"
              isLoading={isPending}
              disabled={!hasValidVersion || isPending}
              className={
                action === 'APPROVE'
                  ? 'bg-emerald-600 hover:bg-emerald-700 text-white'
                  : ''
              }
            >
              {action === 'APPROVE' ? (
                'Confirm Approval'
              ) : action === 'REQUEST_ACTION' ? (
                <>
                  Send Action Request
                  <ArrowRight className="h-3.5 w-3.5 ml-1.5" />
                </>
              ) : (
                'Confirm Rejection'
              )}
            </Button>
          </div>
        </div>
      </div>
    </div>
  );
};
