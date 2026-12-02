import React from 'react';
import {
  AlertCircle,
  CheckCircle2,
  ChevronRight,
  Circle,
  ClipboardCheck,
  Clock,
  Target,
} from 'lucide-react';
import { Button } from '@/components/ui/Button';
import {
  CollegeApprovalStatus,
  CorrectionRequestDto,
  DocumentResponse,
  OnboardingChecklistResponse,
} from '@/types';
import { computeDocumentRequirements } from '@/utils/documentRequirements';

export interface NextActionConfig {
  title: string;
  description: string;
  cta: string | null;
  onClick?: () => void;
}

interface OnboardingChecklistCardProps {
  checklist: OnboardingChecklistResponse;
  isEmailVerified: boolean;
  isFrozen: boolean;
  isDraft: boolean;
  status?: CollegeApprovalStatus;
  hasProfileCompleted: boolean;
  mandatoryDocsCount: number;
  activeDocuments: DocumentResponse[];
  corrections?: CorrectionRequestDto[];
  nextAction: NextActionConfig | null;
  onEditProfile?: () => void;
  onOpenUploadModal?: () => void;
  onSubmitForReview?: () => void;
  onScrollToDocuments?: () => void;
  isSubmitting?: boolean;
  isStartingCorrection?: boolean;
}

type TaskVisualState = 'completed' | 'in_progress' | 'action_required' | 'pending';

interface SetupTaskItem {
  id: string;
  title: string;
  description: string;
  state: TaskVisualState;
  badgeLabel: string;
  onClick?: () => void;
  disabled?: boolean;
}

export const OnboardingChecklistCard: React.FC<OnboardingChecklistCardProps> = ({
  checklist,
  isEmailVerified,
  isFrozen,
  isDraft,
  status,
  hasProfileCompleted,
  mandatoryDocsCount,
  activeDocuments,
  corrections = [],
  nextAction,
  onEditProfile,
  onOpenUploadModal,
  onSubmitForReview,
  onScrollToDocuments,
  isSubmitting = false,
  isStartingCorrection = false,
}) => {
  const emailComplete = isEmailVerified || checklist.emailVerified;
  const docReqs = computeDocumentRequirements(
    activeDocuments,
    corrections,
    checklist
  );
  const docsComplete =
    checklist.requiredDocumentsUploaded || docReqs.mandatoryUploadedCount >= 2;
  const canSubmit = checklist.canSubmitForReview && isDraft && !isFrozen;
  const reviewSubmitted = status === 'APPROVED' || Boolean(isFrozen && !isDraft);

  const conditionalDocsCount = docReqs.uploadedAdditionalCategories.length;
  const requestedDocCorrections = corrections.filter(
    (c) =>
      (c.targetType === 'ADDITIONAL_DOCUMENT' ||
        c.targetType === 'DOCUMENT_ISSUE') &&
      c.targetDocumentCategory &&
      docReqs.requestedAdditionalCategories.includes(c.targetDocumentCategory)
  );
  const openDocCorrections = requestedDocCorrections.filter(
    (c) => c.resolutionStatus === 'OPEN' || c.resolutionStatus === 'REJECTED'
  );

  const conditionalState: TaskVisualState =
    openDocCorrections.length > 0
      ? 'action_required'
      : requestedDocCorrections.length > 0 || conditionalDocsCount > 0
        ? 'completed'
        : 'pending';

  const conditionalBadge =
    openDocCorrections.length > 0
      ? `Action Required (${openDocCorrections.length})`
      : requestedDocCorrections.length > 0
        ? 'Completed'
        : conditionalDocsCount > 0
          ? `Uploaded (${conditionalDocsCount})`
          : 'Optional';

  const submitState: TaskVisualState = reviewSubmitted
    ? 'completed'
    : status === 'ACTION_REQUIRED' && !isDraft
      ? 'action_required'
      : canSubmit
        ? 'in_progress'
        : 'pending';

  const submitBadge =
    status === 'APPROVED'
      ? 'Approved'
      : reviewSubmitted
        ? 'Submitted'
        : status === 'ACTION_REQUIRED' && !isDraft
          ? 'Action Required'
          : canSubmit
            ? 'Ready'
            : 'Pending';

  const tasks: SetupTaskItem[] = [
    {
      id: 'institutional-info',
      title: '1. Institutional Information',
      description: "Provide your college's basic, affiliation and contact details.",
      state: hasProfileCompleted ? 'completed' : isDraft ? 'in_progress' : 'pending',
      badgeLabel: hasProfileCompleted ? 'Completed' : isDraft ? 'In Progress' : 'Pending',
      onClick: isDraft && !isFrozen ? onEditProfile : undefined,
      disabled: !isDraft || isFrozen || !onEditProfile,
    },
    {
      id: 'mandatory-docs',
      title: '2. Mandatory Verification Documents',
      description: 'Upload the two required verification documents.',
      state: docsComplete
        ? 'completed'
        : emailComplete && isDraft
          ? 'in_progress'
          : 'pending',
      badgeLabel: docsComplete
        ? 'Completed'
        : `${Math.min(mandatoryDocsCount, 2)}/2 Uploaded`,
      onClick:
        emailComplete && isDraft && !isFrozen
          ? onOpenUploadModal ?? onScrollToDocuments
          : onScrollToDocuments,
      disabled: !onOpenUploadModal && !onScrollToDocuments,
    },
    ...(docReqs.hasVisibleAdditional
      ? [
        {
          id: 'conditional-docs',
          title: '3. Additional Verification Documents',
          description:
            requestedDocCorrections.length > 0
              ? 'Upload the additional documents requested by the reviewer.'
              : 'Additional uploaded supporting documents.',
          state: conditionalState,
          badgeLabel: conditionalBadge,
          onClick:
            emailComplete && isDraft && !isFrozen
              ? onOpenUploadModal ?? onScrollToDocuments
              : onScrollToDocuments,
          disabled: !onOpenUploadModal && !onScrollToDocuments,
        } as SetupTaskItem,
      ]
      : []),
    {
      id: 'review-submit',
      title: `${docReqs.hasVisibleAdditional ? '4' : '3'}. Review & Submit Application`,
      description: 'Review your information and documents, then submit for verification.',
      state: submitState,
      badgeLabel: submitBadge,
      onClick: canSubmit ? onSubmitForReview : undefined,
      disabled: !canSubmit || !onSubmitForReview || isSubmitting,
    },
  ];

  const getRowStyles = (state: TaskVisualState) => {
    switch (state) {
      case 'completed':
        return 'border-line bg-surface hover:border-emerald-300 dark:hover:border-emerald-700/70';
      case 'in_progress':
        return 'border-blue-300 dark:border-blue-700 bg-blue-50/40 dark:bg-blue-950/25';
      case 'action_required':
        return 'border-amber-300 dark:border-amber-700 bg-amber-50/40 dark:bg-amber-950/20';
      default:
        return 'border-line bg-surface';
    }
  };

  const getBadgeStyles = (state: TaskVisualState) => {
    switch (state) {
      case 'completed':
        return 'bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800/70';
      case 'in_progress':
        return 'bg-blue-50 text-blue-700 border-blue-200 dark:bg-blue-950/60 dark:text-blue-300 dark:border-blue-700/70';
      case 'action_required':
        return 'bg-amber-50 text-amber-800 border-amber-200 dark:bg-amber-950/60 dark:text-amber-300 dark:border-amber-700/70';
      default:
        return 'bg-subtle text-content-secondary border-line';
    }
  };

  const renderStatusIcon = (state: TaskVisualState) => {
    switch (state) {
      case 'completed':
        return (
          <CheckCircle2 className="h-5 w-5 text-emerald-600 dark:text-emerald-400 shrink-0" />
        );
      case 'in_progress':
        return (
          <span className="h-5 w-5 rounded-full border-2 border-blue-600 dark:border-blue-400 flex items-center justify-center shrink-0">
            <Clock className="h-3 w-3 text-blue-600 dark:text-blue-400" />
          </span>
        );
      case 'action_required':
        return (
          <AlertCircle className="h-5 w-5 text-amber-600 dark:text-amber-400 shrink-0" />
        );
      default:
        return <Circle className="h-5 w-5 text-content-secondary/50 shrink-0" />;
    }
  };

  return (
    <div className="rounded-2xl border border-line bg-surface shadow-sm p-5 sm:p-6 space-y-5">
      {/* Header */}
      <div className="flex items-start gap-3">
        <div className="h-9 w-9 rounded-lg bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0 mt-0.5">
          <ClipboardCheck className="h-5 w-5" />
        </div>
        <div>
          <h3 className="text-base font-semibold text-content-primary">
            Your Setup Tasks
          </h3>
          <p className="text-xs text-content-secondary mt-0.5">
            Complete the following steps to submit your application.
          </p>
        </div>
      </div>

      {/* Task Rows */}
      <div className="space-y-3">
        {tasks.map((task) => {
          const isInteractive = Boolean(task.onClick) && !task.disabled;
          return (
            <button
              key={task.id}
              type="button"
              onClick={isInteractive ? task.onClick : undefined}
              disabled={!isInteractive}
              className={`w-full text-left rounded-xl border px-4 py-3.5 flex items-start sm:items-center justify-between gap-3 transition-colors ${getRowStyles(
                task.state
              )} ${isInteractive
                  ? 'cursor-pointer hover:shadow-sm'
                  : 'cursor-default opacity-95'
                }`}
            >
              <div className="flex items-start sm:items-center gap-3.5 min-w-0 flex-1">
                <span className="mt-0.5 sm:mt-0 shrink-0">
                  {renderStatusIcon(task.state)}
                </span>
                <div className="min-w-0 flex-1">
                  <p className="text-sm font-semibold text-content-primary leading-snug">
                    {task.title}
                  </p>
                  <p className="text-xs text-content-secondary mt-0.5 leading-relaxed">
                    {task.description}
                  </p>
                </div>
              </div>

              <div className="flex items-center gap-2 shrink-0 pt-0.5 sm:pt-0">
                <span
                  className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium border whitespace-nowrap ${getBadgeStyles(
                    task.state
                  )}`}
                >
                  {task.badgeLabel}
                </span>
                <ChevronRight
                  className={`h-4 w-4 ${isInteractive
                      ? 'text-content-secondary'
                      : 'text-content-secondary/40'
                    }`}
                />
              </div>
            </button>
          );
        })}
      </div>

      {/* Embedded Next Action Callout */}
      {nextAction && (
        <div className="rounded-xl border border-amber-200/90 dark:border-amber-800/60 bg-amber-50/75 dark:bg-amber-950/25 p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
          <div className="flex items-start gap-3 min-w-0">
            <div className="h-9 w-9 rounded-full bg-amber-100 dark:bg-amber-900/50 text-amber-600 dark:text-amber-400 flex items-center justify-center shrink-0 mt-0.5">
              <Target className="h-5 w-5" />
            </div>
            <div className="min-w-0 space-y-0.5">
              <p className="text-xs font-semibold text-amber-800 dark:text-amber-300">
                Next Action
              </p>
              <p className="text-sm font-semibold text-content-primary">
                {nextAction.title}
              </p>
              <p className="text-xs text-content-secondary leading-relaxed">
                {nextAction.description}
              </p>
            </div>
          </div>

          {nextAction.cta && nextAction.onClick && (
            <Button
              type="button"
              size="sm"
              variant="primary"
              onClick={nextAction.onClick}
              disabled={isStartingCorrection || isSubmitting}
              isLoading={isStartingCorrection || isSubmitting}
              className="shrink-0 self-start sm:self-center px-4 py-2 text-xs font-semibold"
            >
              {nextAction.cta}
              <ChevronRight className="h-4 w-4 ml-1" />
            </Button>
          )}
        </div>
      )}
    </div>
  );
};
