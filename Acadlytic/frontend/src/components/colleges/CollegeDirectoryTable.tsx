import React from 'react';
import { Link } from 'react-router-dom';
import { Eye, Building2 } from 'lucide-react';
import { clsx } from 'clsx';
import { Button } from '@/components/ui';
import type { SuperAdminCollegeSummaryResponse } from '@/types';

interface CollegeDirectoryTableProps {
  colleges: SuperAdminCollegeSummaryResponse[];
  page: number;
  totalPages: number;
  totalElements: number;
  onPageChange: (nextPage: number) => void;
}

const statusBadgeClass = (status: string) => {
  switch (status) {
    case 'ACTIVE':
    case 'APPROVED':
      return 'bg-emerald-100 text-emerald-800';
    case 'SUSPENDED':
    case 'ACTION_REQUIRED':
      return 'bg-amber-100 text-amber-800';
    case 'INACTIVE':
    case 'REJECTED':
      return 'bg-rose-100 text-rose-800';
    default:
      return 'bg-slate-100 text-slate-700';
  }
};

export const CollegeDirectoryTable: React.FC<CollegeDirectoryTableProps> = ({
  colleges,
  page,
  totalPages,
  totalElements,
  onPageChange,
}) => {
  if (colleges.length === 0) {
    return (
      <div className="bg-white rounded-xl border border-slate-200 p-12 text-center">
        <Building2 className="h-10 w-10 text-slate-300 mx-auto mb-3" />
        <h3 className="text-sm font-semibold text-slate-900">
          No colleges found
        </h3>
        <p className="text-sm text-slate-500 mt-1">
          No colleges match your current search or filter criteria.
        </p>
      </div>
    );
  }

  return (
    <div className="bg-white rounded-xl border border-slate-200 overflow-hidden">
      <div className="overflow-x-auto">
        <table className="min-w-full divide-y divide-slate-200 text-sm">
          <thead className="bg-slate-50">
            <tr>
              <th className="px-4 py-3 text-left font-semibold text-slate-600">
                College
              </th>
              <th className="px-4 py-3 text-left font-semibold text-slate-600">
                Location & University
              </th>
              <th className="px-4 py-3 text-left font-semibold text-slate-600">
                Status
              </th>
              <th className="px-4 py-3 text-left font-semibold text-slate-600">
                Active Admin
              </th>
              <th className="px-4 py-3 text-right font-semibold text-slate-600">
                Actions
              </th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-200">
            {colleges.map((college) => (
              <tr key={college.id} className="hover:bg-slate-50">
                <td className="px-4 py-3">
                  <div className="font-medium text-slate-900">
                    {college.name}
                  </div>
                  <div className="text-xs text-slate-500 font-mono">
                    {college.code}
                  </div>
                </td>
                <td className="px-4 py-3">
                  <div className="text-slate-700">
                    {[college.city, college.state].filter(Boolean).join(', ') ||
                      '—'}
                  </div>
                  <div className="text-xs text-slate-500">
                    {college.affiliatedUniversityName || '—'}
                  </div>
                </td>
                <td className="px-4 py-3">
                  <div className="flex flex-wrap gap-1.5">
                    <span
                      className={clsx(
                        'inline-flex items-center px-2 py-0.5 rounded text-xs font-semibold',
                        statusBadgeClass(college.status)
                      )}
                    >
                      {college.status}
                    </span>
                    <span
                      className={clsx(
                        'inline-flex items-center px-2 py-0.5 rounded text-xs font-semibold',
                        statusBadgeClass(college.approvalStatus)
                      )}
                    >
                      {college.approvalStatus}
                    </span>
                  </div>
                </td>
                <td className="px-4 py-3">
                  {college.activeAdminEmail ? (
                    <div>
                      <div className="text-slate-900">
                        {college.activeAdminName || 'Administrator'}
                      </div>
                      <div className="text-xs text-slate-500">
                        {college.activeAdminEmail}
                      </div>
                    </div>
                  ) : (
                    <span className="text-xs text-slate-400 italic">
                      No active admin
                    </span>
                  )}
                </td>
                <td className="px-4 py-3 text-right">
                  <Link to={`/admin/colleges/${college.id}`}>
                    <Button variant="outline" size="sm">
                      <Eye className="h-4 w-4 mr-1.5" />
                      Manage
                    </Button>
                  </Link>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="px-4 py-3 border-t border-slate-200 flex items-center justify-between text-sm text-slate-600">
        <span>
          Showing page {page + 1} of {Math.max(totalPages, 1)} ({totalElements}{' '}
          total)
        </span>
        <div className="flex items-center gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={page <= 0}
            onClick={() => onPageChange(page - 1)}
          >
            Previous
          </Button>
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={page + 1 >= totalPages}
            onClick={() => onPageChange(page + 1)}
          >
            Next
          </Button>
        </div>
      </div>
    </div>
  );
};
