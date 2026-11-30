import React from 'react';
import { Search, RotateCcw } from 'lucide-react';
import { Button, Input, Select } from '@/components/ui';
import type { CollegeListParams, CollegeManagementSortBy } from '@/types';

interface CollegeDirectoryFilterBarProps {
  params: CollegeListParams;
  onChange: (next: Partial<CollegeListParams>) => void;
  onReset: () => void;
}

const SORT_OPTIONS: { value: CollegeManagementSortBy; label: string }[] = [
  { value: 'createdAt', label: 'Created Date' },
  { value: 'updatedAt', label: 'Last Updated' },
  { value: 'name', label: 'College Name' },
  { value: 'code', label: 'College Code' },
  { value: 'status', label: 'Operational Status' },
  { value: 'approvalStatus', label: 'Approval Status' },
  { value: 'city', label: 'City' },
  { value: 'state', label: 'State' },
  { value: 'affiliatedUniversityName', label: 'Affiliated University' },
];

export const CollegeDirectoryFilterBar: React.FC<CollegeDirectoryFilterBarProps> = ({
  params,
  onChange,
  onReset,
}) => {
  return (
    <div className="bg-white rounded-xl border border-slate-200 p-4 space-y-4">
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-3">
        <div className="relative">
          <Search className="h-4 w-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
          <Input
            aria-label="Search colleges"
            placeholder="Search name, code, email, university..."
            value={params.search ?? ''}
            onChange={(e) => onChange({ search: e.target.value, page: 0 })}
            className="pl-9"
          />
        </div>

        <Select
          aria-label="Operational Status"
          value={params.status ?? ''}
          onChange={(e) =>
            onChange({
              status: e.target.value as CollegeListParams['status'],
              page: 0,
            })
          }
          options={[
            { value: '', label: 'All Operational Statuses' },
            { value: 'ACTIVE', label: 'ACTIVE' },
            { value: 'SUSPENDED', label: 'SUSPENDED' },
            { value: 'INACTIVE', label: 'INACTIVE' },
            { value: 'PENDING_VERIFICATION', label: 'PENDING_VERIFICATION' },
          ]}
        />

        <Select
          aria-label="Approval Status"
          value={params.approvalStatus ?? ''}
          onChange={(e) =>
            onChange({
              approvalStatus: e.target.value as CollegeListParams['approvalStatus'],
              page: 0,
            })
          }
          options={[
            { value: '', label: 'All Approval Statuses' },
            { value: 'APPROVED', label: 'APPROVED' },
            { value: 'PENDING', label: 'PENDING' },
            { value: 'ACTION_REQUIRED', label: 'ACTION_REQUIRED' },
            { value: 'REJECTED', label: 'REJECTED' },
          ]}
        />

        <Input
          aria-label="Affiliated University"
          placeholder="Filter by university..."
          value={params.affiliatedUniversity ?? ''}
          onChange={(e) =>
            onChange({ affiliatedUniversity: e.target.value, page: 0 })
          }
        />
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-5 gap-3 items-center">
        <Input
          aria-label="City"
          placeholder="Filter by city..."
          value={params.city ?? ''}
          onChange={(e) => onChange({ city: e.target.value, page: 0 })}
        />

        <Input
          aria-label="State"
          placeholder="Filter by state..."
          value={params.state ?? ''}
          onChange={(e) => onChange({ state: e.target.value, page: 0 })}
        />

        <Select
          aria-label="Sort By"
          value={params.sortBy ?? 'createdAt'}
          onChange={(e) =>
            onChange({
              sortBy: e.target.value as CollegeManagementSortBy,
              page: 0,
            })
          }
          options={SORT_OPTIONS}
        />

        <Select
          aria-label="Sort Direction"
          value={params.sortDirection ?? 'ASC'}
          onChange={(e) =>
            onChange({
              sortDirection: e.target.value as 'ASC' | 'DESC',
              page: 0,
            })
          }
          options={[
            { value: 'ASC', label: 'Ascending' },
            { value: 'DESC', label: 'Descending' },
          ]}
        />

        <div className="flex justify-end">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={onReset}
            className="w-full lg:w-auto"
          >
            <RotateCcw className="h-4 w-4 mr-1.5" />
            Reset Filters
          </Button>
        </div>
      </div>
    </div>
  );
};
