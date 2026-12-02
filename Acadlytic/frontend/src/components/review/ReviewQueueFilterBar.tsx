import React from 'react';
import { AlertCircle, Calendar, RotateCcw, Search } from 'lucide-react';
import { Button } from '@/components/ui/Button';

interface ReviewQueueFilterBarProps {
  search: string;
  onSearchChange: (value: string) => void;
  statusFilter?: string;
  onStatusFilterChange?: (value: string) => void;
  documentReadinessFilter?: string;
  onDocumentReadinessChange?: (value: string) => void;
  revisionStageFilter?: string;
  onRevisionStageChange?: (value: string) => void;
  fromDate: string;
  onFromDateChange: (value: string) => void;
  toDate: string;
  onToDateChange: (value: string) => void;
  sort: string;
  onSortChange: (value: string) => void;
  onClearFilters: () => void;
  hasActiveFilters: boolean;
  dateError?: string | null;
}

export const ReviewQueueFilterBar: React.FC<ReviewQueueFilterBarProps> = ({
  search,
  onSearchChange,
  statusFilter = 'ALL',
  onStatusFilterChange,
  documentReadinessFilter = 'ALL',
  onDocumentReadinessChange,
  revisionStageFilter = 'ALL',
  onRevisionStageChange,
  fromDate,
  onFromDateChange,
  toDate,
  onToDateChange,
  sort,
  onSortChange,
  onClearFilters,
  hasActiveFilters,
  dateError,
}) => {
  return (
    <div className="rounded-2xl border border-line bg-surface p-4 sm:p-5 shadow-sm space-y-4">
      {/* Top Row: Search + Clear Filters */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div className="relative flex-1 max-w-xl">
          <Search className="absolute left-3.5 top-1/2 -translate-y-1/2 h-4 w-4 text-content-secondary" />
          <input
            id="review-queue-search"
            type="text"
            value={search}
            onChange={(e) => onSearchChange(e.target.value)}
            placeholder="Search colleges by name, code, or owner email..."
            aria-label="Search colleges by name, code, or owner email"
            className="w-full pl-10 pr-4 py-2 text-sm text-content-primary bg-app/50 border border-line rounded-xl placeholder:text-content-secondary focus:outline-none focus:ring-2 focus:ring-primary/30 focus:border-primary transition-colors"
          />
        </div>

        <Button
          type="button"
          variant="outline"
          size="sm"
          onClick={onClearFilters}
          disabled={!hasActiveFilters}
          className="inline-flex items-center gap-1.5 text-xs shrink-0 self-start sm:self-auto"
        >
          <RotateCcw className="h-3.5 w-3.5" />
          Clear Filters
        </Button>
      </div>

      {/* Bottom Row: Supported Server-Side Filters & Sort */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-12 gap-3 pt-1 border-t border-line/70">
        {onStatusFilterChange && (
          <div className="lg:col-span-2">
            <label
              htmlFor="review-queue-status"
              className="block text-[11px] font-semibold text-content-secondary mb-1"
            >
              Stage / Status
            </label>
            <select
              id="review-queue-status"
              value={statusFilter}
              onChange={(e) => onStatusFilterChange(e.target.value)}
              className="w-full px-3 py-1.5 text-xs sm:text-sm text-content-primary bg-surface border border-line rounded-lg focus:outline-none focus:ring-2 focus:ring-primary/30 focus:border-primary"
            >
              <option value="ALL">All Active</option>
              <option value="PENDING_REVIEW">Pending Review</option>
              <option value="RESUBMITTED">Resubmitted</option>
              <option value="ACTION_REQUIRED">Action Required</option>
              <option value="REJECTED">Rejected (Eligible)</option>
            </select>
          </div>
        )}

        {onDocumentReadinessChange && (
          <div className="lg:col-span-2">
            <label
              htmlFor="review-queue-readiness"
              className="block text-[11px] font-semibold text-content-secondary mb-1"
            >
              Document Readiness
            </label>
            <select
              id="review-queue-readiness"
              value={documentReadinessFilter}
              onChange={(e) => onDocumentReadinessChange(e.target.value)}
              className="w-full px-3 py-1.5 text-xs sm:text-sm text-content-primary bg-surface border border-line rounded-lg focus:outline-none focus:ring-2 focus:ring-primary/30 focus:border-primary"
            >
              <option value="ALL">All</option>
              <option value="READY_FOR_DECISION">Ready for Decision</option>
              <option value="NEEDS_DOC_REVIEW">Needs Doc Review</option>
              <option value="INCOMPLETE">Incomplete / Rejected</option>
            </select>
          </div>
        )}

        {onRevisionStageChange && (
          <div className="lg:col-span-2">
            <label
              htmlFor="review-queue-stage"
              className="block text-[11px] font-semibold text-content-secondary mb-1"
            >
              Revision Stage
            </label>
            <select
              id="review-queue-stage"
              value={revisionStageFilter}
              onChange={(e) => onRevisionStageChange(e.target.value)}
              className="w-full px-3 py-1.5 text-xs sm:text-sm text-content-primary bg-surface border border-line rounded-lg focus:outline-none focus:ring-2 focus:ring-primary/30 focus:border-primary"
            >
              <option value="ALL">All Stages</option>
              <option value="INITIAL">Initial Submission</option>
              <option value="RESUBMISSION">Resubmission</option>
            </select>
          </div>
        )}

        <div className="lg:col-span-2">
          <label
            htmlFor="review-queue-from-date"
            className="block text-[11px] font-semibold text-content-secondary mb-1"
          >
            Submitted From
          </label>
          <div className="relative">
            <Calendar className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 h-3.5 w-3.5 text-content-secondary" />
            <input
              id="review-queue-from-date"
              type="date"
              value={fromDate}
              onChange={(e) => onFromDateChange(e.target.value)}
              className="w-full pl-9 pr-3 py-1.5 text-xs sm:text-sm text-content-primary bg-surface border border-line rounded-lg focus:outline-none focus:ring-2 focus:ring-primary/30 focus:border-primary"
            />
          </div>
        </div>

        <div className="lg:col-span-2">
          <label
            htmlFor="review-queue-to-date"
            className="block text-[11px] font-semibold text-content-secondary mb-1"
          >
            Submitted To
          </label>
          <div className="relative">
            <Calendar className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 h-3.5 w-3.5 text-content-secondary" />
            <input
              id="review-queue-to-date"
              type="date"
              value={toDate}
              onChange={(e) => onToDateChange(e.target.value)}
              className="w-full pl-9 pr-3 py-1.5 text-xs sm:text-sm text-content-primary bg-surface border border-line rounded-lg focus:outline-none focus:ring-2 focus:ring-primary/30 focus:border-primary"
            />
          </div>
        </div>

        <div className="sm:col-span-2 lg:col-span-2">
          <label
            htmlFor="review-queue-sort"
            className="block text-[11px] font-semibold text-content-secondary mb-1"
          >
            Sort By
          </label>
          <select
            id="review-queue-sort"
            value={sort}
            onChange={(e) => onSortChange(e.target.value)}
            className="w-full px-3 py-1.5 text-xs sm:text-sm text-content-primary bg-surface border border-line rounded-lg focus:outline-none focus:ring-2 focus:ring-primary/30 focus:border-primary"
          >
            <option value="submittedForReviewAt,asc">
              Submitted (Oldest First)
            </option>
            <option value="submittedForReviewAt,desc">
              Submitted (Newest First)
            </option>
            <option value="legalName,asc">College Name (A–Z)</option>
            <option value="legalName,desc">College Name (Z–A)</option>
            <option value="createdAt,asc">Created (Oldest First)</option>
            <option value="createdAt,desc">Created (Newest First)</option>
          </select>
        </div>
      </div>

      {dateError && (
        <div className="flex items-center gap-1.5 text-xs text-rose-600 dark:text-rose-400">
          <AlertCircle className="h-4 w-4 shrink-0" />
          <span>{dateError}</span>
        </div>
      )}
    </div>
  );
};
