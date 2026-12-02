import React from 'react';
import {
  ArrowRight,
  Building2,
  Calendar,
  FileText,
  Info,
  RefreshCw,
  RotateCcw,
  User,
} from 'lucide-react';
import { Button } from '@/components/ui/Button';
import { LoadingSpinner } from '@/components/ui/LoadingSpinner';
import type { ReviewQueueItemResponse } from '@/types';

interface ReviewQueueTableProps {
  items: ReviewQueueItemResponse[];
  isLoading: boolean;
  hasActiveFilters: boolean;
  totalElements: number;
  page: number;
  pageSize: number;
  onReviewClick: (collegeId: number) => void;
  onClearFilters: () => void;
}

export const ReviewQueueTable: React.FC<ReviewQueueTableProps> = ({
  items,
  isLoading,
  hasActiveFilters,
  totalElements,
  page,
  pageSize,
  onReviewClick,
  onClearFilters,
}) => {
  if (isLoading && items.length === 0) {
    return (
      <div className="flex flex-col items-center justify-center p-14 bg-surface rounded-2xl border border-line shadow-sm">
        <LoadingSpinner size="lg" />
        <p className="mt-3 text-sm text-content-secondary font-medium">
          Loading pending registration queue...
        </p>
      </div>
    );
  }

  if (items.length === 0) {
    return (
      <div className="text-center py-14 px-6 bg-surface rounded-2xl border border-line shadow-sm space-y-3">
        <div className="inline-flex items-center justify-center w-12 h-12 rounded-full bg-subtle text-content-secondary">
          <FileText className="h-6 w-6" />
        </div>
        <h3 className="text-base font-semibold text-content-primary">
          {hasActiveFilters
            ? 'No Matching Registrations Found'
            : 'No Applications Pending Review'}
        </h3>
        <p className="text-xs sm:text-sm text-content-secondary max-w-md mx-auto leading-relaxed">
          {hasActiveFilters
            ? 'No pending college registration applications match your current search or date filters.'
            : 'All submitted institutional registration applications have been processed.'}
        </p>
        {hasActiveFilters && (
          <div className="pt-1">
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={onClearFilters}
              className="inline-flex items-center gap-1.5 text-xs"
            >
              <RotateCcw className="h-3.5 w-3.5" />
              Clear Filters
            </Button>
          </div>
        )}
      </div>
    );
  }

  const startIndex = page * pageSize + 1;
  const endIndex = Math.min((page + 1) * pageSize, totalElements);

  const renderRevisionStage = (item: ReviewQueueItemResponse) => {
    const isInitial = item.versionNumber <= 1;
    return (
      <div className="space-y-1">
        <span
          className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-semibold border ${
            isInitial
              ? 'bg-blue-50 text-blue-700 border-blue-200 dark:bg-blue-950/50 dark:text-blue-300 dark:border-blue-800/70'
              : 'bg-indigo-50 text-indigo-700 border-indigo-200 dark:bg-indigo-950/50 dark:text-indigo-300 dark:border-indigo-800/70'
          }`}
        >
          {isInitial ? (
            <FileText className="h-3.5 w-3.5" />
          ) : (
            <RefreshCw className="h-3.5 w-3.5" />
          )}
          {isInitial
            ? 'Initial Submission'
            : `Revision Resubmitted (v${item.versionNumber})`}
        </span>
        {(item.actionRequiredCount > 0 || item.resubmissionCount > 0) && (
          <p className="text-[11px] text-content-secondary font-mono">
            Cycles: {item.actionRequiredCount}/10 · Resubmits: {item.resubmissionCount}/3
          </p>
        )}
      </div>
    );
  };

  const renderDocumentReadiness = (item: ReviewQueueItemResponse) => {
    const accepted = item.acceptedDocCount ?? 0;
    const pending = item.pendingDocCount ?? 0;
    const rejected = item.rejectedDocCount ?? 0;
    const total = item.documentCount;
    const hasBreakdown =
      item.acceptedDocCount !== undefined || item.pendingDocCount !== undefined;
    const pct = total > 0 ? Math.round((accepted / total) * 100) : 0;

    return (
      <div className="space-y-1.5 min-w-[180px]">
        <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
          <span className="font-semibold text-content-primary">
            {item.documentCount}/{item.requiredDocCount ?? 2}{' '}
            {item.documentCount === 1 ? 'doc' : 'docs'}
          </span>
          {item.readyForApproval ? (
            <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800/70">
              Ready for Decision
            </span>
          ) : rejected > 0 ? (
            <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-semibold bg-rose-50 text-rose-700 border border-rose-200 dark:bg-rose-950/50 dark:text-rose-300 dark:border-rose-800/70">
              {rejected} Rejected
            </span>
          ) : pending > 0 ? (
            <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-semibold bg-amber-50 text-amber-800 border border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800/70">
              Needs Doc Review ({pending})
            </span>
          ) : (
            <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-medium bg-blue-50 text-blue-700 border border-blue-200 dark:bg-blue-950/50 dark:text-blue-300 dark:border-blue-800/70">
              {item.status === 'PENDING'
                ? 'Awaiting Review'
                : item.status.replace('_', ' ')}
            </span>
          )}
        </div>
        {hasBreakdown ? (
          <div className="flex items-center gap-2">
            <div className="flex-1 h-1.5 rounded-full bg-subtle overflow-hidden">
              <div
                className="h-full rounded-full bg-primary transition-all"
                style={{ width: `${pct}%` }}
              />
            </div>
            <span className="text-[10px] font-mono text-content-secondary">
              {pct}%
            </span>
          </div>
        ) : (
          <p className="inline-flex items-center gap-1 text-[11px] text-content-secondary">
            <Info className="h-3 w-3 shrink-0" />
            <span>Review progress unavailable</span>
          </p>
        )}
      </div>
    );
  };

  const formatSubmitted = (iso: string) => {
    const d = new Date(iso);
    if (Number.isNaN(d.getTime())) return '—';
    return d.toLocaleString(undefined, {
      day: '2-digit',
      month: 'short',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
    });
  };

  return (
    <div className="rounded-2xl border border-line bg-surface shadow-sm overflow-hidden">
      {/* Table Card Header */}
      <div className="px-5 py-4 border-b border-line flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2.5">
          <div className="h-8 w-8 rounded-lg bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
            <FileText className="h-4 w-4" />
          </div>
          <h2 className="text-base font-semibold text-content-primary">
            Registration Queue ({totalElements})
          </h2>
        </div>
        <span className="text-xs text-content-secondary">
          Showing {startIndex}–{endIndex} of {totalElements} registrations
        </span>
      </div>

      {/* Desktop Table */}
      <div className="hidden md:block overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="border-b border-line bg-subtle/50 text-xs font-semibold text-content-secondary">
              <th className="py-3 px-5">College / Code</th>
              <th className="py-3 px-4">College Owner Contact</th>
              <th className="py-3 px-4">Revision Stage</th>
              <th className="py-3 px-4">Documents &amp; Review Readiness</th>
              <th className="py-3 px-4">Submitted / Revision</th>
              <th className="py-3 px-5 text-right sticky right-0 bg-subtle/95 backdrop-blur-sm z-10">
                Action
              </th>
            </tr>
          </thead>
          <tbody className="divide-y divide-line text-sm">
            {items.map((item) => (
              <tr
                key={item.collegeId}
                className="hover:bg-subtle/40 transition-colors"
              >
                {/* College / Code */}
                <td className="py-4 px-5 align-middle">
                  <div className="flex items-center gap-3 min-w-[200px]">
                    <div className="h-9 w-9 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
                      <Building2 className="h-4 w-4" />
                    </div>
                    <div className="min-w-0">
                      <p className="font-semibold text-content-primary text-sm leading-snug break-words">
                        {item.legalName}
                      </p>
                      <p className="text-xs font-mono text-content-secondary mt-0.5">
                        {item.collegeCode}
                      </p>
                    </div>
                  </div>
                </td>

                {/* College Owner Contact */}
                <td className="py-4 px-4 align-middle">
                  <div className="flex items-start gap-2 max-w-[230px]">
                    <User className="h-4 w-4 text-content-secondary shrink-0 mt-0.5" />
                    <div className="min-w-0 flex-1">
                      <p
                        className="text-xs sm:text-sm font-medium text-content-primary truncate"
                        title={item.adminName}
                      >
                        {item.adminName}
                      </p>
                      <p
                        className="text-xs text-content-secondary truncate"
                        title={item.adminEmail}
                      >
                        {item.adminEmail}
                      </p>
                    </div>
                  </div>
                </td>

                {/* Revision Stage */}
                <td className="py-4 px-4 align-middle">
                  {renderRevisionStage(item)}
                </td>

                {/* Documents & Review Readiness */}
                <td className="py-4 px-4 align-middle">
                  {renderDocumentReadiness(item)}
                </td>

                {/* Submitted / Revision */}
                <td className="py-4 px-4 align-middle text-xs">
                  <div className="space-y-1 whitespace-nowrap">
                    <div className="flex items-center gap-1.5 text-content-primary font-medium">
                      <Calendar className="h-3.5 w-3.5 text-content-secondary shrink-0" />
                      <span>{formatSubmitted(item.submittedForReviewAt)}</span>
                    </div>
                    <p className="text-[11px] text-content-secondary">
                      Revision v{item.versionNumber} · {item.status}
                    </p>
                  </div>
                </td>

                {/* Action */}
                <td className="py-4 px-5 align-middle text-right sticky right-0 bg-surface z-10 shadow-[-6px_0_8px_-6px_rgba(0,0,0,0.08)]">
                  <Button
                    type="button"
                    variant="primary"
                    size="sm"
                    onClick={() => onReviewClick(item.collegeId)}
                    className="inline-flex items-center gap-1.5 text-xs font-semibold"
                  >
                    <span>Review</span>
                    <ArrowRight className="h-3.5 w-3.5" />
                  </Button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {/* Mobile Registration Cards */}
      <div className="md:hidden divide-y divide-line">
        {items.map((item) => (
          <div key={item.collegeId} className="p-4 space-y-3">
            <div className="flex items-start justify-between gap-3">
              <div className="flex items-start gap-2.5 min-w-0">
                <div className="h-9 w-9 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
                  <Building2 className="h-4 w-4" />
                </div>
                <div className="min-w-0">
                  <p className="font-semibold text-content-primary text-sm leading-snug break-words">
                    {item.legalName}
                  </p>
                  <p className="text-xs font-mono text-content-secondary">
                    {item.collegeCode}
                  </p>
                </div>
              </div>
              <Button
                type="button"
                variant="primary"
                size="sm"
                onClick={() => onReviewClick(item.collegeId)}
                className="shrink-0 text-xs"
              >
                Review
                <ArrowRight className="h-3.5 w-3.5 ml-1" />
              </Button>
            </div>

            <div className="grid grid-cols-1 gap-2 text-xs bg-subtle/40 rounded-xl p-3 border border-line/70">
              <div className="flex items-center gap-2">
                <User className="h-3.5 w-3.5 text-content-secondary shrink-0" />
                <span className="font-medium text-content-primary">
                  {item.adminName}
                </span>
                <span className="text-content-secondary truncate">
                  ({item.adminEmail})
                </span>
              </div>
              <div className="flex items-center gap-2 text-content-secondary">
                <Calendar className="h-3.5 w-3.5 shrink-0" />
                <span>Submitted {formatSubmitted(item.submittedForReviewAt)}</span>
              </div>
            </div>

            <div className="flex flex-wrap items-center justify-between gap-3 pt-1">
              {renderRevisionStage(item)}
              {renderDocumentReadiness(item)}
            </div>
          </div>
        ))}
      </div>
    </div>
  );
};
