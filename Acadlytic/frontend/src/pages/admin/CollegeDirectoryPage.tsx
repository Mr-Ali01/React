import React, { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { Building2, ChevronRight, Home } from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { LoadingSpinner, ErrorState } from '@/components/ui';
import {
  CollegeDirectoryFilterBar,
  CollegeDirectoryTable,
} from '@/components/colleges';
import { useColleges } from '@/hooks/useCollegeManagement';
import type { CollegeListParams, CollegeManagementSortBy } from '@/types';

const DEFAULT_PARAMS: CollegeListParams = {
  search: '',
  status: '',
  approvalStatus: '',
  affiliatedUniversity: '',
  city: '',
  state: '',
  page: 0,
  size: 20,
  sortBy: 'createdAt',
  sortDirection: 'ASC',
};

const VALID_STATUSES = new Set([
  'ACTIVE',
  'SUSPENDED',
  'INACTIVE',
  'PENDING_VERIFICATION',
]);

export const CollegeDirectoryPage: React.FC = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const rawStatus = searchParams.get('status')?.toUpperCase() ?? '';
  const initialStatus = (
    VALID_STATUSES.has(rawStatus) ? rawStatus : ''
  ) as CollegeListParams['status'];

  const [params, setParams] = useState<CollegeListParams>(() => ({
    ...DEFAULT_PARAMS,
    status: initialStatus,
  }));
  const [searchInput, setSearchInput] = useState<string>(params.search ?? '');

  // Debounce search input into query params while keeping UI input responsive
  useEffect(() => {
    const timer = window.setTimeout(() => {
      setParams((prev) => {
        if ((prev.search ?? '') === searchInput) return prev;
        return { ...prev, search: searchInput, page: 0 };
      });
    }, 300);
    return () => window.clearTimeout(timer);
  }, [searchInput]);

  const { data, isLoading, isError, refetch } = useColleges(params);

  const handleParamsChange = (next: Partial<CollegeListParams>) => {
    setParams((prev) => ({ ...prev, ...next }));
  };

  const handleSortChange = (sortField: CollegeManagementSortBy) => {
    setParams((prev) => {
      const isSameField = prev.sortBy === sortField;
      const nextDirection =
        isSameField && prev.sortDirection === 'ASC' ? 'DESC' : 'ASC';
      return {
        ...prev,
        sortBy: sortField,
        sortDirection: nextDirection,
        page: 0,
      };
    });
  };

  const handleReset = () => {
    setSearchInput('');
    setParams(DEFAULT_PARAMS);
    if (searchParams.toString()) {
      setSearchParams({}, { replace: true });
    }
  };

  const hasActiveFilters = Boolean(
    searchInput.trim() ||
      params.status ||
      params.approvalStatus ||
      params.affiliatedUniversity?.trim() ||
      params.city?.trim() ||
      params.state?.trim() ||
      params.sortBy !== DEFAULT_PARAMS.sortBy ||
      params.sortDirection !== DEFAULT_PARAMS.sortDirection
  );

  const totalElements = data?.totalElements ?? 0;
  const currentPage = data?.page ?? params.page ?? 0;
  const pageSize = params.size ?? 20;
  const currentCount = data?.content?.length ?? 0;
  const startItem = totalElements === 0 ? 0 : currentPage * pageSize + 1;
  const endItem =
    totalElements === 0 ? 0 : Math.min(startItem + currentCount - 1, totalElements);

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
            <span className="font-semibold text-primary">College Directory</span>
          </nav>

          <div className="flex items-start gap-3.5">
            <div className="h-11 w-11 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
              <Building2 className="h-5 w-5" />
            </div>
            <div>
              <h1 className="text-xl sm:text-2xl font-bold tracking-tight text-content-primary">
                College Directory
              </h1>
              <p className="text-sm text-content-secondary mt-0.5">
                Search, filter, and manage onboarded college tenants, profiles,
                statuses, and institutional owners.
              </p>
            </div>
          </div>
        </div>

        {/* Search & Filter Panel */}
        <CollegeDirectoryFilterBar
          params={{ ...params, search: searchInput }}
          hasActiveFilters={hasActiveFilters}
          onSearchChange={setSearchInput}
          onChange={handleParamsChange}
          onReset={handleReset}
        />

        {/* Results Summary */}
        {!isLoading && !isError && data && (
          <div className="flex flex-wrap items-center justify-between gap-2 text-xs sm:text-sm">
            <span className="font-semibold text-content-primary">
              {totalElements} {totalElements === 1 ? 'College' : 'Colleges'} Found
            </span>
            <span className="text-content-secondary">
              {totalElements === 0
                ? 'Showing 0 of 0'
                : `Showing ${startItem}–${endItem} of ${totalElements}`}
            </span>
          </div>
        )}

        {/* Directory Table / States */}
        {isLoading ? (
          <div className="py-14 flex flex-col items-center justify-center rounded-2xl border border-line bg-surface shadow-sm">
            <LoadingSpinner size="lg" />
            <p className="mt-3 text-sm text-content-secondary font-medium">
              Loading college directory...
            </p>
          </div>
        ) : isError || !data ? (
          <ErrorState
            title="Failed to load colleges"
            message="Could not retrieve the college directory. Please try again."
            onRetry={() => refetch()}
          />
        ) : (
          <CollegeDirectoryTable
            colleges={data.content}
            page={data.page}
            pageSize={pageSize}
            totalPages={data.totalPages}
            totalElements={data.totalElements}
            sortBy={params.sortBy ?? 'createdAt'}
            sortDirection={params.sortDirection ?? 'ASC'}
            hasActiveFilters={hasActiveFilters}
            onPageChange={(nextPage) => handleParamsChange({ page: nextPage })}
            onPageSizeChange={(nextSize) =>
              handleParamsChange({ size: nextSize, page: 0 })
            }
            onSortChange={handleSortChange}
            onResetFilters={handleReset}
          />
        )}
      </div>
    </PageContainer>
  );
};
