import React from 'react';
import { Search, RotateCcw } from 'lucide-react';
import { Button, Input, Select } from '@/components/ui';
import type { CollegeListParams, CollegeManagementSortBy } from '@/types';

interface CollegeDirectoryFilterBarProps {
  params: CollegeListParams;
  hasActiveFilters?: boolean;
  onSearchChange?: (value: string) => void;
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

export const CollegeDirectoryFilterBar: React.FC<
  CollegeDirectoryFilterBarProps
> = ({ params, hasActiveFilters = false, onSearchChange, onChange, onReset }) => {
  return (
    <div className="rounded-2xl border border-line bg-surface p-4 sm:p-5 shadow-sm space-y-4">
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-12 gap-3.5 items-end">
        <div className="lg:col-span-6 space-y-1.5">
          <label
            htmlFor="college-directory-search"
            className="block text-xs font-semibold text-content-secondary"
          >
            Search Colleges
          </label>
          <div className="relative">
            <Search className="h-4 w-4 text-content-secondary absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
            <Input
              id="college-directory-search"
              aria-label="Search colleges"
              placeholder="Search by college name, code, owner email, or university..."
              value={params.search ?? ''}
              onChange={(e) => {
                if (onSearchChange) {
                  onSearchChange(e.target.value);
                } else {
                  onChange({ search: e.target.value, page: 0 });
                }
              }}
              className="pl-9"
            />
          </div>
        </div>

        <div className="lg:col-span-3 space-y-1.5">
          <label
            htmlFor="college-directory-status"
            className="block text-xs font-semibold text-content-secondary"
          >
            Operational Status
          </label>
          <Select
            id="college-directory-status"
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
              { value: 'ACTIVE', label: 'Active' },
              { value: 'SUSPENDED', label: 'Suspended' },
              { value: 'INACTIVE', label: 'Inactive' },
              { value: 'PENDING_VERIFICATION', label: 'Pending Verification' },
            ]}
          />
        </div>

        <div className="lg:col-span-3 space-y-1.5">
          <label
            htmlFor="college-directory-approval"
            className="block text-xs font-semibold text-content-secondary"
          >
            Approval Status
          </label>
          <Select
            id="college-directory-approval"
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
              { value: 'APPROVED', label: 'Approved' },
              { value: 'PENDING', label: 'Pending' },
              { value: 'ACTION_REQUIRED', label: 'Action Required' },
              { value: 'REJECTED', label: 'Rejected' },
            ]}
          />
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-12 gap-3.5 items-end">
        <div className="lg:col-span-3 space-y-1.5">
          <label
            htmlFor="college-directory-university"
            className="block text-xs font-semibold text-content-secondary"
          >
            Affiliated University
          </label>
          <Input
            id="college-directory-university"
            aria-label="Affiliated University"
            placeholder="Filter by university..."
            value={params.affiliatedUniversity ?? ''}
            onChange={(e) =>
              onChange({ affiliatedUniversity: e.target.value, page: 0 })
            }
          />
        </div>

        <div className="lg:col-span-2 space-y-1.5">
          <label
            htmlFor="college-directory-city"
            className="block text-xs font-semibold text-content-secondary"
          >
            City
          </label>
          <Input
            id="college-directory-city"
            aria-label="City"
            placeholder="Filter by city..."
            value={params.city ?? ''}
            onChange={(e) => onChange({ city: e.target.value, page: 0 })}
          />
        </div>

        <div className="lg:col-span-2 space-y-1.5">
          <label
            htmlFor="college-directory-state"
            className="block text-xs font-semibold text-content-secondary"
          >
            State
          </label>
          <Input
            id="college-directory-state"
            aria-label="State"
            placeholder="Filter by state..."
            value={params.state ?? ''}
            onChange={(e) => onChange({ state: e.target.value, page: 0 })}
          />
        </div>

        <div className="lg:col-span-2 space-y-1.5">
          <label
            htmlFor="college-directory-sort-by"
            className="block text-xs font-semibold text-content-secondary"
          >
            Sort By
          </label>
          <Select
            id="college-directory-sort-by"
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
        </div>

        <div className="lg:col-span-2 space-y-1.5">
          <label
            htmlFor="college-directory-sort-dir"
            className="block text-xs font-semibold text-content-secondary"
          >
            Direction
          </label>
          <Select
            id="college-directory-sort-dir"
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
        </div>

        <div className="sm:col-span-2 lg:col-span-1 flex justify-end">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={onReset}
            disabled={!hasActiveFilters}
            className="w-full lg:w-auto h-10 px-3 whitespace-nowrap"
            title="Reset all filters and sorting"
          >
            <RotateCcw className="h-3.5 w-3.5 mr-1.5" />
            Reset
          </Button>
        </div>
      </div>
    </div>
  );
};
