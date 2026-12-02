import React from 'react';
import {
  AlertCircle,
  CheckCircle2,
  Clock,
  FileEdit,
  History,
  Lock,
  RefreshCw,
  XCircle,
} from 'lucide-react';
import { Button } from '@/components/ui/Button';
import { isApplicationFrozenInReview, isDraftEditable } from '@/hooks/useOnboarding';
import { MyApplicationResponse } from '@/types';

interface OnboardingStatusBannerProps {
  application: MyApplicationResponse;
  onStartCorrection?: () => void;
  isStartingCorrection?: boolean;
  onOpenHistory?: () => void;
}

export const OnboardingStatusBanner: React.FC<OnboardingStatusBannerProps> = ({
  application,
  onStartCorrection,
  isStartingCorrection = false,
  onOpenHistory,
}) => {
  const { currentRevision, resubmission, checklist, college } = application;
  const status = currentRevision.status;
  const isFrozen = isApplicationFrozenInReview(currentRevision, checklist);
  const isDraft = isDraftEditable(currentRevision);

  const getStatusBadge = () => {
    switch (status) {
      case 'PENDING':
        if (isFrozen) {
          return {
            bg: 'bg-sky-50 text-sky-800 border-sky-200 dark:bg-sky-950/50 dark:text-sky-300 dark:border-sky-800/70',
            icon: <Clock className="h-4 w-4 text-sky-600 dark:text-sky-400" />,
            label: 'Under Review — Application Frozen',
          };
        }
        return {
          bg: 'bg-sky-50 text-sky-800 border-sky-200 dark:bg-sky-950/50 dark:text-sky-300 dark:border-sky-800/70',
          icon: <Clock className="h-4 w-4 text-sky-600 dark:text-sky-400" />,
          label: 'Draft — Pending Submission',
        };
      case 'ACTION_REQUIRED':
        return {
          bg: 'bg-amber-50 text-amber-800 border-amber-300 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800/70',
          icon: <AlertCircle className="h-4 w-4 text-amber-600 dark:text-amber-400" />,
          label: 'Action Required — Corrections Needed',
        };
      case 'REJECTED':
        return {
          bg: 'bg-rose-50 text-rose-800 border-rose-200 dark:bg-rose-950/50 dark:text-rose-300 dark:border-rose-800/70',
          icon: <XCircle className="h-4 w-4 text-rose-600 dark:text-rose-400" />,
          label: 'Application Rejected',
        };
      case 'APPROVED':
        return {
          bg: 'bg-emerald-50 text-emerald-800 border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800/70',
          icon: <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400" />,
          label: 'Application Approved',
        };
      default:
        return {
          bg: 'bg-subtle text-content-primary border-line',
          icon: <AlertCircle className="h-4 w-4 text-content-secondary" />,
          label: status,
        };
    }
  };

  const badge = getStatusBadge();

  // Show "Start Correction Draft" if ACTION_REQUIRED or non-permanent REJECTED, and currently uneditable (not a draft)
  const canStartCorrection =
    (status === 'ACTION_REQUIRED' || status === 'REJECTED') &&
    !currentRevision.isDraft &&
    checklist.canStartCorrectionDraft;

  return (
    <div className="bg-surface border border-line rounded-2xl shadow-sm p-5 sm:p-6 space-y-4">
      {/* Top Row: Title, Status Badge, Revision Badge, History Button */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div className="space-y-1">
          <div className="flex flex-wrap items-center gap-2">
            <h2 className="text-lg sm:text-xl font-bold text-content-primary tracking-tight">
              {college.name}
            </h2>
            <span
              className={`inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold border ${badge.bg}`}
            >
              {badge.icon}
              {badge.label}
            </span>
            <span className="inline-flex items-center px-2.5 py-1 rounded-md text-xs font-medium bg-subtle text-content-primary border border-line">
              {`Revision v${currentRevision.versionNumber}${currentRevision.isDraft ? ' (Draft)' : ''}`}
            </span>
          </div>
          <p className="text-xs sm:text-sm text-content-secondary">
            College Code:{' '}
            <span className="font-mono font-semibold text-content-primary">
              {college.code}
            </span>
          </p>
        </div>

        <div className="flex items-center gap-2">
          {onOpenHistory && application.revisionHistory?.length > 0 && (
            <Button
              variant="outline"
              size="sm"
              onClick={onOpenHistory}
              className="text-xs"
            >
              <History className="h-3.5 w-3.5 mr-1.5" />
              Revision History ({application.revisionHistory.length})
            </Button>
          )}

          {canStartCorrection && onStartCorrection && (
            <Button
              variant="primary"
              size="sm"
              onClick={onStartCorrection}
              isLoading={isStartingCorrection}
              className="text-xs bg-amber-600 hover:bg-amber-700 text-white"
            >
              <RefreshCw className="h-3.5 w-3.5 mr-1.5" />
              Start Correction Draft
            </Button>
          )}
        </div>
      </div>

      {/* Resubmission Counters and Allowances */}
      {resubmission && (
        <div className="flex flex-wrap items-center gap-4 text-xs text-content-secondary bg-subtle/70 border border-line rounded-xl p-3">
          <div className="flex items-center gap-1.5">
            <span className="font-semibold text-content-primary">
              Rejection Resubmissions:
            </span>
            <span className="font-mono font-bold text-content-primary">
              {resubmission.resubmissionCount} / {resubmission.maxRejections}
            </span>
          </div>
          <span className="text-line">|</span>
          <div className="flex items-center gap-1.5">
            <span className="font-semibold text-content-primary">
              Action Required Cycles:
            </span>
            <span className="font-mono font-bold text-content-primary">
              {resubmission.actionRequiredCount} / {resubmission.maxActionRequired}
            </span>
          </div>
          {!checklist.canStartCorrectionDraft && status === 'REJECTED' && (
            <>
              <span className="text-line">|</span>
              <span className="text-rose-600 dark:text-rose-400 font-semibold flex items-center gap-1">
                <XCircle className="h-3.5 w-3.5" />
                Maximum resubmissions reached. Further revisions are locked.
              </span>
            </>
          )}
        </div>
      )}

      {/* Frozen in Review Banner */}
      {isFrozen && (
        <div className="flex items-start gap-3 p-3.5 rounded-xl bg-sky-50 dark:bg-sky-950/40 border border-sky-200 dark:border-sky-800/60 text-sky-900 dark:text-sky-200 text-sm">
          <Lock className="h-5 w-5 text-sky-600 dark:text-sky-400 mt-0.5 shrink-0" />
          <div className="space-y-1">
            <p className="font-semibold">Application Locked for Review</p>
            <p className="text-xs text-sky-800 dark:text-sky-300 leading-relaxed">
              Your application is currently under Super Admin review. Details, documents, and submissions
              are locked and cannot be modified until the review process concludes.
            </p>
          </div>
        </div>
      )}

      {/* Unsubmitted Draft Notice */}
      {isDraft && (
        <div className="flex items-start gap-3 p-3.5 rounded-xl bg-amber-50 dark:bg-amber-950/35 border border-amber-200 dark:border-amber-800/60 text-amber-900 dark:text-amber-200 text-sm">
          <FileEdit className="h-5 w-5 text-amber-600 dark:text-amber-400 mt-0.5 shrink-0" />
          <div className="space-y-1">
            <p className="font-semibold">
              {currentRevision.versionNumber === 1
                ? 'Initial Application Draft'
                : 'Unsubmitted Correction Draft'}
            </p>
            <p className="text-xs text-amber-800 dark:text-amber-300 leading-relaxed">
              {currentRevision.versionNumber === 1
                ? `You are currently working in your initial application draft (v${currentRevision.versionNumber}). Complete institutional information, upload the mandatory verification documents, and submit when ready.`
                : `You are currently working in an unsubmitted correction draft (v${currentRevision.versionNumber}). Update profile information, upload requested documents, and submit the revised application when ready.`}
            </p>
          </div>
        </div>
      )}
    </div>
  );
};
