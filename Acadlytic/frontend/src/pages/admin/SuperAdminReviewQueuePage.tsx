import React, { useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  AlertTriangle,
  Building2,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  FileText,
  Home,
  Hourglass,
  RefreshCw,
} from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { Button } from '@/components/ui/Button';
import { Alert } from '@/components/ui/Alert';
import {
  ReviewQueueFilterBar,
  ReviewQueueTable,
} from '@/components/review';
import { useReviewQueue } from '@/hooks/useCollegeReview';
import { useSuperAdminDashboardSummary } from '@/hooks/useSuperAdminDashboard';
import type { ReviewQueueParams } from '@/types';

export const SuperAdminReviewQueuePage: React.FC = () => {
  const navigate = useNavigate();

  // Filter & Pagination States (oldest-pending-first default preserved)
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [documentReadinessFilter, setDocumentReadinessFilter] = useState('ALL');
  const [revisionStageFilter, setRevisionStageFilter] = useState('ALL');
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [sort, setSort] = useState('submittedForReviewAt,asc');
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(20);

  // Validate Date Range client-side
  const dateError = useMemo(() => {
    if (fromDate && toDate) {
      const from = new Date(fromDate);
      const to = new Date(toDate);
      if (from > to) {
        return 'Start date cannot be after end date.';
      }
    }
    return null;
  }, [fromDate, toDate]);

  // Construct server-side query parameters
  const queryParams = useMemo<ReviewQueueParams>(() => {
    const params: ReviewQueueParams = {
      page,
      size: pageSize,
      sort,
    };

    if (search.trim()) {
      params.search = search.trim();
    }
    if (statusFilter !== 'ALL') {
      params.status = statusFilter;
    }
    if (documentReadinessFilter !== 'ALL') {
      params.documentReadiness = documentReadinessFilter;
    }
    if (revisionStageFilter !== 'ALL') {
      params.revisionStage = revisionStageFilter;
    }

    if (fromDate && !dateError) {
      params.from = new Date(`${fromDate}T00:00:00.000Z`).toISOString();
    }
    if (toDate && !dateError) {
      params.to = new Date(`${toDate}T23:59:59.999Z`).toISOString();
    }

    return params;
  }, [
    search,
    statusFilter,
    documentReadinessFilter,
    revisionStageFilter,
    fromDate,
    toDate,
    sort,
    page,
    pageSize,
    dateError,
  ]);

  const { data, isLoading, error, refetch } = useReviewQueue(queryParams);
  const { data: summary, isLoading: summaryLoading } =
    useSuperAdminDashboardSummary();

  const hasActiveFilters = Boolean(
    search.trim() ||
      statusFilter !== 'ALL' ||
      documentReadinessFilter !== 'ALL' ||
      revisionStageFilter !== 'ALL' ||
      fromDate ||
      toDate ||
      sort !== 'submittedForReviewAt,asc'
  );

  const handleSearchChange = (value: string) => {
    setSearch(value);
    setPage(0);
  };

  const handleStatusFilterChange = (value: string) => {
    setStatusFilter(value);
    setPage(0);
  };

  const handleDocumentReadinessChange = (value: string) => {
    setDocumentReadinessFilter(value);
    setPage(0);
  };

  const handleRevisionStageChange = (value: string) => {
    setRevisionStageFilter(value);
    setPage(0);
  };

  const handleFromDateChange = (value: string) => {
    setFromDate(value);
    setPage(0);
  };

  const handleToDateChange = (value: string) => {
    setToDate(value);
    setPage(0);
  };

  const handleSortChange = (value: string) => {
    setSort(value);
    setPage(0);
  };

  const handlePageSizeChange = (newSize: number) => {
    setPageSize(newSize);
    setPage(0);
  };

  const handleClearFilters = () => {
    setSearch('');
    setStatusFilter('ALL');
    setDocumentReadinessFilter('ALL');
    setRevisionStageFilter('ALL');
    setFromDate('');
    setToDate('');
    setSort('submittedForReviewAt,asc');
    setPage(0);
  };

  const handleReviewClick = (collegeId: number) => {
    navigate(`/admin/colleges/reviews/${collegeId}`);
  };

  const totalPages = data?.totalPages || 0;
  const totalElements = data?.totalElements || 0;
  const items = data?.content || [];

  // Authoritative global queue counts from SuperAdminDashboardSummaryResponse
  const awaitingReviewCount =
    typeof summary?.pendingApprovals === 'number'
      ? summary.pendingApprovals
      : null;
  const actionRequiredCount =
    typeof summary?.actionRequiredApplications === 'number'
      ? summary.actionRequiredApplications
      : null;

  // Build compact page number list
  const visiblePageNumbers = useMemo(() => {
    if (totalPages <= 5) {
      return Array.from({ length: totalPages }, (_, i) => i);
    }
    const pages = new Set<number>([0, totalPages - 1, page]);
    if (page - 1 >= 0) pages.add(page - 1);
    if (page + 1 < totalPages) pages.add(page + 1);
    return Array.from(pages).sort((a, b) => a - b);
  }, [page, totalPages]);

  return (
    <PageContainer maxWidth="7xl">
      <div className="space-y-6">
        {/* Breadcrumb & Page Header */}
        <div className="space-y-3">
          <nav
            aria-label="Breadcrumb"
            className="flex items-center gap-1.5 text-xs text-content-secondary"
          >
            <Link
              to="/admin/dashboard"
              className="inline-flex items-center gap-1 hover:text-content-primary transition-colors"
            >
              <Home className="h-3.5 w-3.5" />
              <span>College Management</span>
            </Link>
            <ChevronRight className="h-3.5 w-3.5" />
            <span className="font-semibold text-primary">Approval Queue</span>
          </nav>

          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
            <div className="flex items-start gap-3.5">
              <div className="h-11 w-11 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
                <Building2 className="h-5 w-5" />
              </div>
              <div>
                <h1 className="text-xl sm:text-2xl font-bold tracking-tight text-content-primary">
                  College Approval Queue
                </h1>
                <p className="text-sm text-content-secondary mt-0.5">
                  Review institutional registrations, verify submitted details and documents, and approve or return for corrections.
                </p>
              </div>
            </div>
          </div>
        </div>

        {/* 4-Card Summary Layout */}
        <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
          {/* 1. Awaiting Review */}
          <div className="rounded-2xl border border-line bg-surface p-4 sm:p-5 shadow-sm flex items-start gap-3.5">
            <div className="h-11 w-11 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
              <Hourglass className="h-5 w-5" />
            </div>
            <div className="min-w-0 flex-1">
              <p className="text-xs font-medium text-content-secondary">
                Awaiting Review
              </p>
              <div className="flex flex-wrap items-baseline justify-between gap-2 mt-1">
                <span className="text-2xl font-bold text-content-primary tracking-tight">
                  {summaryLoading && awaitingReviewCount === null
                    ? '…'
                    : awaitingReviewCount !== null
                    ? awaitingReviewCount
                    : '—'}
                </span>
                <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-semibold bg-blue-50 text-blue-700 border border-blue-200 dark:bg-blue-950/50 dark:text-blue-300 dark:border-blue-800/70">
                  Pending Queue
                </span>
              </div>
            </div>
          </div>

          {/* 2. Ready for Decision */}
          <div className="rounded-2xl border border-line bg-surface p-4 sm:p-5 shadow-sm flex items-start gap-3.5">
            <div className="h-11 w-11 rounded-xl bg-emerald-50 dark:bg-emerald-950/50 border border-emerald-100 dark:border-emerald-800/60 text-emerald-600 dark:text-emerald-400 flex items-center justify-center shrink-0">
              <CheckCircle2 className="h-5 w-5" />
            </div>
            <div className="min-w-0 flex-1">
              <p className="text-xs font-medium text-content-secondary">
                Ready for Decision
              </p>
              <div className="flex flex-wrap items-baseline justify-between gap-2 mt-1">
                <span className="text-2xl font-bold text-content-primary tracking-tight">
                  {summaryLoading && !summary
                    ? '—'
                    : (summary?.readyForDecisionCount ?? 0)}
                </span>
                <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800/70">
                  Fully reviewed
                </span>
              </div>
            </div>
          </div>

          {/* 3. Needs Document Review */}
          <div className="rounded-2xl border border-line bg-surface p-4 sm:p-5 shadow-sm flex items-start gap-3.5">
            <div className="h-11 w-11 rounded-xl bg-amber-50 dark:bg-amber-950/50 border border-amber-100 dark:border-amber-800/60 text-amber-600 dark:text-amber-400 flex items-center justify-center shrink-0">
              <FileText className="h-5 w-5" />
            </div>
            <div className="min-w-0 flex-1">
              <p className="text-xs font-medium text-content-secondary">
                Needs Document Review
              </p>
              <div className="flex flex-wrap items-baseline justify-between gap-2 mt-1">
                <span className="text-2xl font-bold text-content-primary tracking-tight">
                  {summaryLoading && !summary
                    ? '—'
                    : (summary?.needsDocumentReviewCount ?? 0)}
                </span>
                <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-semibold bg-amber-50 text-amber-800 border border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800/70">
                  Docs pending
                </span>
              </div>
            </div>
          </div>

          {/* 4. Action Required Follow-ups */}
          <div className="rounded-2xl border border-line bg-surface p-4 sm:p-5 shadow-sm flex items-start gap-3.5">
            <div className="h-11 w-11 rounded-xl bg-rose-50 dark:bg-rose-950/50 border border-rose-100 dark:border-rose-800/60 text-rose-600 dark:text-rose-400 flex items-center justify-center shrink-0">
              <AlertTriangle className="h-5 w-5" />
            </div>
            <div className="min-w-0 flex-1">
              <p className="text-xs font-medium text-content-secondary">
                Action Required Follow-ups
              </p>
              <div className="flex flex-wrap items-baseline justify-between gap-2 mt-1">
                <span className="text-2xl font-bold text-content-primary tracking-tight">
                  {summaryLoading && actionRequiredCount === null
                    ? '…'
                    : actionRequiredCount !== null
                    ? actionRequiredCount
                    : '—'}
                </span>
                <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-semibold bg-rose-50 text-rose-700 border border-rose-200 dark:bg-rose-950/50 dark:text-rose-300 dark:border-rose-800/70">
                  Response pending
                </span>
              </div>
            </div>
          </div>
        </div>

        {/* Error Alert with Retry */}
        {error && (
          <Alert variant="error" title="Failed to Load Review Queue">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
              <span>
                An error occurred while communicating with the review service.
              </span>
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => refetch()}
                className="shrink-0 text-xs"
              >
                <RefreshCw className="h-3.5 w-3.5 mr-1.5" />
                Retry
              </Button>
            </div>
          </Alert>
        )}

        {/* Filter & Search Panel */}
        <ReviewQueueFilterBar
          search={search}
          onSearchChange={handleSearchChange}
          statusFilter={statusFilter}
          onStatusFilterChange={handleStatusFilterChange}
          documentReadinessFilter={documentReadinessFilter}
          onDocumentReadinessChange={handleDocumentReadinessChange}
          revisionStageFilter={revisionStageFilter}
          onRevisionStageChange={handleRevisionStageChange}
          fromDate={fromDate}
          onFromDateChange={handleFromDateChange}
          toDate={toDate}
          onToDateChange={handleToDateChange}
          sort={sort}
          onSortChange={handleSortChange}
          onClearFilters={handleClearFilters}
          hasActiveFilters={hasActiveFilters}
          dateError={dateError}
        />

        {/* Registration Queue Table & Mobile Cards */}
        <ReviewQueueTable
          items={items}
          isLoading={isLoading}
          hasActiveFilters={hasActiveFilters}
          totalElements={totalElements}
          page={page}
          pageSize={pageSize}
          onReviewClick={handleReviewClick}
          onClearFilters={handleClearFilters}
        />

        {/* Pagination Bar */}
        {!isLoading && totalElements > 0 && (
          <div className="rounded-2xl border border-line bg-surface px-5 py-3.5 shadow-sm flex flex-col sm:flex-row sm:items-center justify-between gap-4">
            <div className="text-xs text-content-secondary">
              Showing{' '}
              <span className="font-semibold text-content-primary">
                {page * pageSize + 1}–{Math.min((page + 1) * pageSize, totalElements)}
              </span>{' '}
              of{' '}
              <span className="font-semibold text-content-primary">
                {totalElements}
              </span>{' '}
              registrations
            </div>

            <div className="flex flex-wrap items-center gap-4">
              {/* Rows per page */}
              <div className="flex items-center gap-2 text-xs text-content-secondary">
                <label htmlFor="review-queue-page-size">Rows per page:</label>
                <select
                  id="review-queue-page-size"
                  value={pageSize}
                  onChange={(e) => handlePageSizeChange(Number(e.target.value))}
                  className="px-2 py-1 text-xs font-medium text-content-primary bg-surface border border-line rounded-lg focus:outline-none focus:ring-2 focus:ring-primary/30"
                >
                  <option value={5}>5</option>
                  <option value={10}>10</option>
                  <option value={20}>20</option>
                  <option value={50}>50</option>
                </select>
              </div>

              {/* Page Buttons */}
              <div className="flex items-center gap-1.5">
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => setPage((p) => Math.max(0, p - 1))}
                  disabled={page === 0}
                  aria-label="Previous page"
                  className="h-8 px-2.5"
                >
                  <ChevronLeft className="h-4 w-4" />
                </Button>

                {visiblePageNumbers.map((pageNum, idx) => {
                  const prev = visiblePageNumbers[idx - 1];
                  const showEllipsis = prev !== undefined && pageNum - prev > 1;
                  return (
                    <React.Fragment key={pageNum}>
                      {showEllipsis && (
                        <span className="px-1.5 text-xs text-content-secondary">
                          …
                        </span>
                      )}
                      <button
                        type="button"
                        onClick={() => setPage(pageNum)}
                        aria-current={page === pageNum ? 'page' : undefined}
                        className={`h-8 min-w-[32px] px-2.5 rounded-lg text-xs font-semibold border transition-colors ${
                          page === pageNum
                            ? 'bg-primary text-white border-primary'
                            : 'bg-surface text-content-primary border-line hover:bg-subtle'
                        }`}
                      >
                        {pageNum + 1}
                      </button>
                    </React.Fragment>
                  );
                })}

                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => setPage((p) => p + 1)}
                  disabled={page >= totalPages - 1}
                  aria-label="Next page"
                  className="h-8 px-2.5"
                >
                  <ChevronRight className="h-4 w-4" />
                </Button>
              </div>
            </div>
          </div>
        )}
      </div>
    </PageContainer>
  );
};
