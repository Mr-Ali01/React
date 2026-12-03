import React from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowDown,
  ArrowUp,
  ArrowUpDown,
  Building2,
  ChevronLeft,
  ChevronRight,
  Eye,
  MapPin,
  RotateCcw,
  User,
} from 'lucide-react';
import { clsx } from 'clsx';
import { Button } from '@/components/ui';
import type {
  CollegeManagementSortBy,
  SuperAdminCollegeSummaryResponse,
} from '@/types';

interface CollegeDirectoryTableProps {
  colleges: SuperAdminCollegeSummaryResponse[];
  page: number;
  pageSize?: number;
  totalPages: number;
  totalElements: number;
  sortBy?: CollegeManagementSortBy;
  sortDirection?: 'ASC' | 'DESC';
  hasActiveFilters?: boolean;
  onPageChange: (nextPage: number) => void;
  onPageSizeChange?: (nextSize: number) => void;
  onSortChange?: (field: CollegeManagementSortBy) => void;
  onResetFilters?: () => void;
}

const OPERATIONAL_STATUS_LABELS: Record<string, string> = {
  ACTIVE: 'Active',
  SUSPENDED: 'Suspended',
  INACTIVE: 'Inactive',
  PENDING_VERIFICATION: 'Pending Verification',
};

const APPROVAL_STATUS_LABELS: Record<string, string> = {
  APPROVED: 'Approved',
  PENDING: 'Pending',
  ACTION_REQUIRED: 'Action Required',
  REJECTED: 'Rejected',
};

const formatOperationalStatus = (status: string) =>
  OPERATIONAL_STATUS_LABELS[status] || status.replace(/_/g, ' ');

const formatApprovalStatus = (status: string) =>
  APPROVAL_STATUS_LABELS[status] || status.replace(/_/g, ' ');

const statusBadgeClass = (status: string) => {
  switch (status) {
    case 'ACTIVE':
    case 'APPROVED':
      return 'bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800/70';
    case 'SUSPENDED':
    case 'ACTION_REQUIRED':
      return 'bg-amber-50 text-amber-800 border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800/70';
    case 'INACTIVE':
    case 'REJECTED':
      return 'bg-rose-50 text-rose-700 border-rose-200 dark:bg-rose-950/50 dark:text-rose-300 dark:border-rose-800/70';
    case 'PENDING_VERIFICATION':
    case 'PENDING':
      return 'bg-blue-50 text-blue-700 border-blue-200 dark:bg-blue-950/50 dark:text-blue-300 dark:border-blue-800/70';
    default:
      return 'bg-subtle text-content-secondary border-line';
  }
};

export const CollegeDirectoryTable: React.FC<CollegeDirectoryTableProps> = ({
  colleges,
  page,
  pageSize = 20,
  totalPages,
  totalElements,
  sortBy = 'createdAt',
  sortDirection = 'ASC',
  hasActiveFilters = false,
  onPageChange,
  onPageSizeChange,
  onSortChange,
  onResetFilters,
}) => {
  if (colleges.length === 0) {
    return (
      <div className="rounded-2xl border border-line bg-surface p-12 text-center shadow-sm space-y-3">
        <div className="inline-flex h-12 w-12 items-center justify-center rounded-full bg-subtle text-content-secondary">
          <Building2 className="h-6 w-6" />
        </div>
        <h3 className="text-base font-semibold text-content-primary">
          No colleges found
        </h3>
        <p className="text-sm text-content-secondary max-w-md mx-auto">
          No colleges match your current search or filter criteria.
        </p>
        {hasActiveFilters && onResetFilters && (
          <div className="pt-1">
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={onResetFilters}
            >
              <RotateCcw className="h-3.5 w-3.5 mr-1.5" />
              Reset Filters
            </Button>
          </div>
        )}
      </div>
    );
  }

  const renderSortIcon = (field: CollegeManagementSortBy) => {
    if (sortBy !== field) {
      return <ArrowUpDown className="h-3.5 w-3.5 text-content-secondary/70" />;
    }
    return sortDirection === 'ASC' ? (
      <ArrowUp className="h-3.5 w-3.5 text-primary" />
    ) : (
      <ArrowDown className="h-3.5 w-3.5 text-primary" />
    );
  };

  const renderSortableHeader = (
    label: string,
    field: CollegeManagementSortBy
  ) => {
    if (!onSortChange) {
      return <span>{label}</span>;
    }
    return (
      <button
        type="button"
        onClick={() => onSortChange(field)}
        className="inline-flex items-center gap-1.5 hover:text-content-primary transition-colors font-semibold"
      >
        <span>{label}</span>
        {renderSortIcon(field)}
      </button>
    );
  };

  const startItem = totalElements === 0 ? 0 : page * pageSize + 1;
  const endItem =
    totalElements === 0
      ? 0
      : Math.min(startItem + colleges.length - 1, totalElements);

  return (
    <div className="rounded-2xl border border-line bg-surface shadow-sm overflow-hidden">
      {/* Desktop & Tablet Table View */}
      <div className="hidden md:block overflow-x-auto">
        <table className="min-w-full divide-y divide-line text-sm">
          <thead className="bg-subtle/60">
            <tr>
              <th className="px-4 py-3 text-left text-xs font-semibold uppercase tracking-wider text-content-secondary">
                {renderSortableHeader('College', 'name')}
              </th>
              <th className="px-4 py-3 text-left text-xs font-semibold uppercase tracking-wider text-content-secondary">
                {renderSortableHeader('Location & University', 'city')}
              </th>
              <th className="px-4 py-3 text-left text-xs font-semibold uppercase tracking-wider text-content-secondary">
                {renderSortableHeader('Status', 'status')}
              </th>
              <th className="px-4 py-3 text-left text-xs font-semibold uppercase tracking-wider text-content-secondary">
                College Owner
              </th>
              <th className="px-4 py-3 text-right text-xs font-semibold uppercase tracking-wider text-content-secondary">
                Actions
              </th>
            </tr>
          </thead>
          <tbody className="divide-y divide-line">
            {colleges.map((college) => {
              const locationText = [college.city, college.state]
                .filter(Boolean)
                .join(', ');

              return (
                <tr
                  key={college.id}
                  className="hover:bg-subtle/40 transition-colors"
                >
                  <td className="px-4 py-3.5 align-middle">
                    <div className="flex items-center gap-3 min-w-0">
                      <div className="h-9 w-9 rounded-lg bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
                        <Building2 className="h-4 w-4" />
                      </div>
                      <div className="min-w-0">
                        <div className="font-semibold text-content-primary break-words leading-snug">
                          {college.name}
                        </div>
                        <div className="text-xs text-content-secondary font-mono mt-0.5">
                          {college.code}
                        </div>
                      </div>
                    </div>
                  </td>

                  <td className="px-4 py-3.5 align-middle">
                    <div className="flex items-start gap-2">
                      <MapPin className="h-4 w-4 text-content-secondary shrink-0 mt-0.5" />
                      <div className="min-w-0">
                        <div className="text-sm text-content-primary">
                          {locationText || '—'}
                        </div>
                        <div className="text-xs text-content-secondary mt-0.5">
                          {college.affiliatedUniversityName || '—'}
                        </div>
                      </div>
                    </div>
                  </td>

                  <td className="px-4 py-3.5 align-middle">
                    <div className="flex flex-wrap items-center gap-1.5">
                      <span
                        title="Operational Status"
                        className={clsx(
                          'inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold border whitespace-nowrap',
                          statusBadgeClass(college.status)
                        )}
                      >
                        {formatOperationalStatus(college.status)}
                      </span>
                      <span
                        title="Approval Status"
                        className={clsx(
                          'inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold border whitespace-nowrap',
                          statusBadgeClass(college.approvalStatus)
                        )}
                      >
                        {formatApprovalStatus(college.approvalStatus)}
                      </span>
                    </div>
                  </td>

                  <td className="px-4 py-3.5 align-middle">
                    {college.activeAdminEmail ? (
                      <div className="flex items-start gap-2">
                        <User className="h-4 w-4 text-content-secondary shrink-0 mt-0.5" />
                        <div className="min-w-0">
                          <div className="font-medium text-content-primary">
                            {college.activeAdminName || 'College Owner'}
                          </div>
                          <div className="text-xs text-content-secondary break-all">
                            {college.activeAdminEmail}
                          </div>
                        </div>
                      </div>
                    ) : (
                      <span className="text-xs text-content-secondary italic">
                        No active owner
                      </span>
                    )}
                  </td>

                  <td className="px-4 py-3.5 align-middle text-right">
                    <Link to={`/admin/colleges/${college.id}`}>
                      <Button variant="outline" size="sm" className="whitespace-nowrap">
                        <Eye className="h-3.5 w-3.5 mr-1.5" />
                        Manage
                      </Button>
                    </Link>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>

      {/* Mobile Card View */}
      <div className="md:hidden divide-y divide-line">
        {colleges.map((college) => {
          const locationText = [college.city, college.state]
            .filter(Boolean)
            .join(', ');

          return (
            <div key={college.id} className="p-4 space-y-3">
              <div className="flex items-start justify-between gap-3">
                <div className="flex items-start gap-2.5 min-w-0">
                  <div className="h-9 w-9 rounded-lg bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
                    <Building2 className="h-4 w-4" />
                  </div>
                  <div className="min-w-0">
                    <div className="font-semibold text-sm text-content-primary break-words">
                      {college.name}
                    </div>
                    <div className="text-xs text-content-secondary font-mono">
                      {college.code}
                    </div>
                  </div>
                </div>
                <Link to={`/admin/colleges/${college.id}`} className="shrink-0">
                  <Button variant="outline" size="sm">
                    <Eye className="h-3.5 w-3.5 mr-1.5" />
                    Manage
                  </Button>
                </Link>
              </div>

              <div className="flex flex-wrap items-center gap-1.5">
                <span
                  className={clsx(
                    'inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold border',
                    statusBadgeClass(college.status)
                  )}
                >
                  {formatOperationalStatus(college.status)}
                </span>
                <span
                  className={clsx(
                    'inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold border',
                    statusBadgeClass(college.approvalStatus)
                  )}
                >
                  {formatApprovalStatus(college.approvalStatus)}
                </span>
              </div>

              <div className="grid grid-cols-1 gap-1.5 text-xs text-content-secondary">
                <div className="flex items-center gap-1.5">
                  <MapPin className="h-3.5 w-3.5 shrink-0" />
                  <span>
                    {locationText || '—'}
                    {college.affiliatedUniversityName
                      ? ` · ${college.affiliatedUniversityName}`
                      : ''}
                  </span>
                </div>
                <div className="flex items-center gap-1.5">
                  <User className="h-3.5 w-3.5 shrink-0" />
                  {college.activeAdminEmail ? (
                    <span>
                      <strong className="font-medium text-content-primary">
                        {college.activeAdminName || 'College Owner'}
                      </strong>{' '}
                      ({college.activeAdminEmail})
                    </span>
                  ) : (
                    <span className="italic">No active owner</span>
                  )}
                </div>
              </div>
            </div>
          );
        })}
      </div>

      {/* Pagination Footer */}
      <div className="px-4 py-3 border-t border-line bg-subtle/30 flex flex-wrap items-center justify-between gap-3 text-xs sm:text-sm text-content-secondary">
        <div className="flex flex-wrap items-center gap-3">
          {onPageSizeChange && (
            <div className="flex items-center gap-2">
              <label
                htmlFor="college-directory-page-size"
                className="text-xs font-medium text-content-secondary"
              >
                Rows per page:
              </label>
              <select
                id="college-directory-page-size"
                value={pageSize}
                onChange={(e) => onPageSizeChange(Number(e.target.value))}
                className="h-8 rounded-lg border border-line bg-surface px-2 text-xs font-medium text-content-primary focus:outline-none focus:ring-2 focus:ring-primary/30"
              >
                {[10, 20, 50, 100].map((sizeOpt) => (
                  <option key={sizeOpt} value={sizeOpt}>
                    {sizeOpt}
                  </option>
                ))}
              </select>
            </div>
          )}
          <span>
            Showing {startItem}–{endItem} of {totalElements} (Page {page + 1} of{' '}
            {Math.max(totalPages, 1)})
          </span>
        </div>

        <div className="flex items-center gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={page <= 0}
            onClick={() => onPageChange(page - 1)}
          >
            <ChevronLeft className="h-4 w-4 mr-1" />
            Previous
          </Button>
          <span className="inline-flex h-8 min-w-[2rem] items-center justify-center rounded-lg bg-primary px-2.5 text-xs font-semibold text-white">
            {page + 1}
          </span>
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={page + 1 >= totalPages}
            onClick={() => onPageChange(page + 1)}
          >
            Next
            <ChevronRight className="h-4 w-4 ml-1" />
          </Button>
        </div>
      </div>
    </div>
  );
};
