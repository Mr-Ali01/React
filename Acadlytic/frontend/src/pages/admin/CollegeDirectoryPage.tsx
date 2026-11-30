import React, { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Building2 } from 'lucide-react';
import { LoadingSpinner, ErrorState } from '@/components/ui';
import {
  CollegeDirectoryFilterBar,
  CollegeDirectoryTable,
} from '@/components/colleges';
import { useColleges } from '@/hooks/useCollegeManagement';
import type { CollegeListParams } from '@/types';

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

const VALID_STATUSES = new Set(['ACTIVE', 'SUSPENDED', 'INACTIVE']);

export const CollegeDirectoryPage: React.FC = () => {
  const [searchParams] = useSearchParams();
  const rawStatus = searchParams.get('status')?.toUpperCase() ?? '';
  const initialStatus = (
    VALID_STATUSES.has(rawStatus) ? rawStatus : ''
  ) as CollegeListParams['status'];
  const [params, setParams] = useState<CollegeListParams>(() => ({
    ...DEFAULT_PARAMS,
    status: initialStatus,
  }));
  const { data, isLoading, isError, refetch } = useColleges(params);

  const handleParamsChange = (next: Partial<CollegeListParams>) => {
    setParams((prev) => ({ ...prev, ...next }));
  };

  const handleReset = () => {
    setParams(DEFAULT_PARAMS);
  };

  return (
    <div className="space-y-6">
      <div className="flex items-center gap-3">
        <div className="p-2.5 bg-indigo-50 rounded-xl border border-indigo-100">
          <Building2 className="h-6 w-6 text-indigo-600" />
        </div>
        <div>
          <h1 className="text-2xl font-bold text-slate-900">
            College Directory
          </h1>
          <p className="text-sm text-slate-500">
            Search, filter, and manage onboarded college tenants, profiles,
            statuses, and administrators.
          </p>
        </div>
      </div>

      <CollegeDirectoryFilterBar
        params={params}
        onChange={handleParamsChange}
        onReset={handleReset}
      />

      {isLoading ? (
        <div className="py-12 flex justify-center">
          <LoadingSpinner />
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
          totalPages={data.totalPages}
          totalElements={data.totalElements}
          onPageChange={(nextPage) => handleParamsChange({ page: nextPage })}
        />
      )}
    </div>
  );
};
