import { requireSavedResponse, useFormFeedback } from '@/hooks/useFormFeedback';

import React, { useEffect, useState } from 'react';
import {
  Calendar,
  CheckCircle2,
  Eye,
  Lock,
  Plus,
  RotateCcw,
  Star,
} from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { EmptyState, KpiCard, StatusBadge } from '@/components/dashboard';
import {
  Alert,
  Button,
  Card,
  ErrorState,
  Input,
  LoadingSpinner,
  Modal,
  Select,
} from '@/components/ui';
import {
  getAcademicYearErrorMessage,
  useAcademicYearDetail,
  useAcademicYears,
  useAcademicYearSummary,
  useCloseAcademicYear,
  useCreateAcademicYear,
  useSetCurrentAcademicYear,
  useUpdateAcademicYear,
} from '@/hooks/useAcademicYears';
import type { AcademicYearStatus } from '@/types/academicYears';

function minimumEndDate(startDate: string): string {
  if (!startDate) return '';
  const [year, month, day] = startDate.split('-');
  const anniversaryYear = Number(year) + 1;
  // A February 29 start always falls back to February 28 in the following year.
  const anniversaryDay = month === '02' && day === '29' ? '28' : day;
  return `${String(anniversaryYear).padStart(4, '0')}-${month}-${anniversaryDay}`;
}

function dateRangeError(startDate: string, endDate: string, minimum: string): string | undefined {
  if (!startDate || !endDate) return undefined;
  const end = Number(endDate.replace(/-/g, ''));
  if (end < Number(startDate.replace(/-/g, ''))) {
    return 'End date must be on or after start date.';
  }
  if (end < Number(minimum.replace(/-/g, ''))) {
    return `End Date must be at least one calendar year after Start Date (${minimum} or later).`;
  }
  return undefined;
}

const STATUS_FILTER_OPTIONS = [
  { value: '', label: 'All Statuses' },
  { value: 'ACTIVE', label: 'Active' },
  { value: 'CLOSED', label: 'Closed' },
];

export const AcademicYearsPage: React.FC = () => {
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState<AcademicYearStatus | ''>('');
  const [page, setPage] = useState(0);
  const pageSize = 10;

  const { data: summary } = useAcademicYearSummary();
  const {
    data: listPage,
    isLoading,
    isError,
    error,
    refetch,
  } = useAcademicYears({ search, status, page, size: pageSize });

  const [bannerMsg, setBannerMsg] = useState<string | null>(null);
  const [createOpen, setCreateOpen] = useState(false);
  const [selectedId, setSelectedId] = useState<number | null>(null);

  // Create form state
  const [newCode, setNewCode] = useState('');
  const [newName, setNewName] = useState('');
  const [newStartDate, setNewStartDate] = useState('');
  const [newEndDate, setNewEndDate] = useState('');
  const [newSetAsCurrent, setNewSetAsCurrent] = useState(false);
  const [createError, setCreateError] = useState<string | null>(null);

  // Detail/Edit state
  const {
    data: detail,
    isLoading: detailLoading,
    isError: detailIsError,
    error: detailError,
    refetch: refetchDetail,
  } = useAcademicYearDetail(selectedId);

  const [editCode, setEditCode] = useState('');
  const [editName, setEditName] = useState('');
  const [editStartDate, setEditStartDate] = useState('');
  const [editEndDate, setEditEndDate] = useState('');
  const [detailErrorMsg, setDetailErrorMsg] = useState<string | null>(null);
  const [confirmClose, setConfirmClose] = useState(false);

  const createMutation = useCreateAcademicYear();
  const updateMutation = useUpdateAcademicYear();
  const setCurrentMutation = useSetCurrentAcademicYear();
  const closeMutation = useCloseAcademicYear();

  useEffect(() => {
    if (detail) {
      setEditCode(detail.code);
      setEditName(detail.name);
      setEditStartDate(detail.startDate);
      setEditEndDate(detail.endDate);
      setDetailErrorMsg(null);
      setConfirmClose(false);
    }
  }, [detail]);

  const handleResetFilters = () => {
    setSearch('');
    setStatus('');
    setPage(0);
  };

  const resetCreateForm = () => {
    setNewCode('');
    setNewName('');
    setNewStartDate('');
    setNewEndDate('');
    setNewSetAsCurrent(false);
    setCreateError(null);
  };

  const feedback = useFormFeedback(createOpen || Boolean(selectedId));
  const createMinimum = minimumEndDate(newStartDate);
  const createDateError = dateRangeError(newStartDate, newEndDate, createMinimum);
  const editDatesChanged = Boolean(detail &&
    (editStartDate !== detail.startDate || editEndDate !== detail.endDate));
  const savedDatesAreShort = Boolean(detail &&
    dateRangeError(detail.startDate, detail.endDate, minimumEndDate(detail.startDate)));
  const editMinimum = savedDatesAreShort && !editDatesChanged ? detail?.endDate : minimumEndDate(editStartDate);
  const editDateError = editDatesChanged
    ? dateRangeError(editStartDate, editEndDate, minimumEndDate(editStartDate))
    : undefined;

  const handleCreateSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setCreateError(null);
    if (!newCode.trim() || !newName.trim() || !newStartDate || !newEndDate) {
      setCreateError('Code, name, start date, and end date are required.');
      return;
    }
    if (createDateError) return;
    if (!feedback.begin()) return;
    try {
      const created = requireSavedResponse(await createMutation.mutateAsync({
        code: newCode.trim(),
        name: newName.trim(),
        startDate: newStartDate,
        endDate: newEndDate,
        setAsCurrent: newSetAsCurrent,
      }));
      await feedback.saved('Academic year created successfully', created.code);
      setCreateOpen(false);
      resetCreateForm();
    } catch (err) {
      const message = getAcademicYearErrorMessage(err, 'Failed to create academic year.');
      if (await feedback.failed(err, 'Unable to save academic year', message)) {
        setCreateError(message);
      }
    } finally {
      feedback.end();
    }
  };

  const handleUpdateSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!detail) return;
    setDetailErrorMsg(null);
    if (!editCode.trim() || !editName.trim() || !editStartDate || !editEndDate) {
      setDetailErrorMsg('Code, name, start date, and end date are required.');
      return;
    }
    if (editDateError) return;
    if (!feedback.begin()) return;
    try {
      const updated = requireSavedResponse(await updateMutation.mutateAsync({
        academicYearId: detail.id,
        payload: {
          code: editCode.trim(),
          name: editName.trim(),
          startDate: editStartDate,
          endDate: editEndDate,
          expectedVersion: detail.version,
        },
      }));
      await feedback.saved('Academic year updated successfully', updated.code);
      setSelectedId(null);
    } catch (err) {
      const message = getAcademicYearErrorMessage(err, 'Failed to update academic year.');
      if (await feedback.failed(err, 'Unable to save academic year', message)) {
        setDetailErrorMsg(message);
      }
    } finally {
      feedback.end();
    }
  };

  const handleSetCurrent = async () => {
    if (!detail) return;
    setDetailErrorMsg(null);
    try {
      const updated = await setCurrentMutation.mutateAsync({
        academicYearId: detail.id,
        payload: { expectedVersion: detail.version },
      });
      setBannerMsg(`${updated.code} is now set as the current academic year.`);
    } catch (err) {
      setDetailErrorMsg(getAcademicYearErrorMessage(err, 'Failed to set current academic year.'));
    }
  };

  const handleCloseYear = async () => {
    if (!detail) return;
    setDetailErrorMsg(null);
    try {
      const closed = await closeMutation.mutateAsync({
        academicYearId: detail.id,
        payload: { expectedVersion: detail.version },
      });
      setConfirmClose(false);
      setBannerMsg(`Academic year ${closed.code} has been closed.`);
    } catch (err) {
      setDetailErrorMsg(getAcademicYearErrorMessage(err, 'Failed to close academic year.'));
    }
  };

  const items = listPage?.content ?? [];
  const totalPages = listPage?.totalPages ?? 0;
  const anyDetailMutating =
    updateMutation.isPending || setCurrentMutation.isPending || closeMutation.isPending;

  return (
    <PageContainer
      title="Academic Years"
      subtitle="Manage college academic years, current year selection, and controlled year closure."
      breadcrumbs={[{ label: 'Academic Management' }, { label: 'Academic Years' }]}
      actions={
        <Button
          type="button"
          onClick={() => {
            resetCreateForm();
            setCreateOpen(true);
          }}
        >
          <Plus className="h-4 w-4 mr-1.5" />
          Create Academic Year
        </Button>
      }
    >
      <div className="space-y-6">
        {bannerMsg && (
          <Alert variant="success">
            <div className="flex items-center justify-between gap-2">
              <span>{bannerMsg}</span>
              <button
                type="button"
                onClick={() => setBannerMsg(null)}
                className="text-xs underline"
              >
                Dismiss
              </button>
            </div>
          </Alert>
        )}

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
          <KpiCard
            label="Total Academic Years"
            value={summary ? String(summary.totalCount) : null}
            helperText="Configured for this college"
            icon={Calendar}
            tone="info"
          />
          <KpiCard
            label="Active Years"
            value={summary ? String(summary.activeCount) : null}
            helperText={summary ? `${summary.closedCount} closed` : 'Operational years'}
            icon={CheckCircle2}
            tone="success"
          />
          <KpiCard
            label="Current Academic Year"
            value={summary ? (summary.currentAcademicYearCode ?? 'Not Set') : null}
            helperText={summary?.currentAcademicYearName ?? 'Select an active year as current'}
            icon={Star}
            tone="warning"
          />
        </div>

        <Card>
          <div className="p-4 flex flex-col md:flex-row gap-3 items-stretch md:items-end justify-between border-b border-slate-200 dark:border-slate-800">
            <div className="flex-1 min-w-[220px]">
              <Input
                label="Search"
                placeholder="Search by code or name..."
                value={search}
                onChange={(e) => {
                  setSearch(e.target.value);
                  setPage(0);
                }}
              />
            </div>
            <div className="w-full md:w-52">
              <Select
                label="Status"
                options={STATUS_FILTER_OPTIONS}
                value={status}
                onChange={(e) => {
                  setStatus(e.target.value as AcademicYearStatus | '');
                  setPage(0);
                }}
              />
            </div>
            <Button type="button" variant="secondary" onClick={handleResetFilters}>
              <RotateCcw className="h-4 w-4 mr-1.5" />
              Reset
            </Button>
          </div>

          {isLoading ? (
            <div className="p-10 flex justify-center">
              <LoadingSpinner text="Loading academic years..." />
            </div>
          ) : isError ? (
            <div className="p-6">
              <ErrorState
                title="Unable to load academic years"
                message={getAcademicYearErrorMessage(error, 'Failed to fetch academic years.')}
                onRetry={() => refetch()}
              />
            </div>
          ) : items.length === 0 ? (
            <div className="p-6">
              <EmptyState
                title="No academic years found"
                description={
                  search || status
                    ? 'No academic years match your current search or filter criteria.'
                    : 'Create your first academic year to begin configuring batches and enrollments.'
                }
              />
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-slate-200 dark:divide-slate-800 text-sm">
                <thead className="bg-slate-50 dark:bg-slate-900/50">
                  <tr>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">
                      Code
                    </th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">
                      Name
                    </th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">
                      Duration
                    </th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">
                      Current
                    </th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">
                      Status
                    </th>
                    <th className="px-4 py-3 text-right font-medium text-slate-600 dark:text-slate-300">
                      Actions
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                  {items.map((ay) => (
                    <tr
                      key={ay.id}
                      className="hover:bg-slate-50/70 dark:hover:bg-slate-800/40 transition-colors"
                    >
                      <td className="px-4 py-3 font-mono font-medium text-slate-900 dark:text-slate-100">
                        {ay.code}
                      </td>
                      <td className="px-4 py-3 text-slate-800 dark:text-slate-200">{ay.name}</td>
                      <td className="px-4 py-3 text-slate-600 dark:text-slate-300">
                        {ay.startDate} to {ay.endDate}
                      </td>
                      <td className="px-4 py-3">
                        {ay.current ? (
                          <StatusBadge variant="success" label="Current" />
                        ) : (
                          <span className="text-xs text-slate-400">—</span>
                        )}
                      </td>
                      <td className="px-4 py-3">
                        <StatusBadge
                          variant={ay.status === 'ACTIVE' ? 'success' : 'neutral'}
                          label={ay.status}
                        />
                      </td>
                      <td className="px-4 py-3 text-right">
                        <Button
                          type="button"
                          variant="secondary"
                          size="sm"
                          onClick={() => setSelectedId(ay.id)}
                        >
                          <Eye className="h-3.5 w-3.5 mr-1" />
                          View
                        </Button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          {totalPages > 1 && (
            <div className="px-4 py-3 flex items-center justify-between border-t border-slate-200 dark:border-slate-800 text-sm">
              <span className="text-slate-500 dark:text-slate-400">
                Page {page + 1} of {totalPages} ({listPage?.totalElements ?? 0} total)
              </span>
              <div className="flex items-center gap-2">
                <Button
                  type="button"
                  variant="secondary"
                  size="sm"
                  disabled={page === 0}
                  onClick={() => setPage((p) => Math.max(0, p - 1))}
                >
                  Previous
                </Button>
                <Button
                  type="button"
                  variant="secondary"
                  size="sm"
                  disabled={page + 1 >= totalPages}
                  onClick={() => setPage((p) => p + 1)}
                >
                  Next
                </Button>
              </div>
            </div>
          )}
        </Card>
      </div>

      {/* Create Academic Year Modal */}
      <Modal
        formFeedback={feedback}
        isOpen={createOpen}
        onClose={() => setCreateOpen(false)}
        title="Create Academic Year"
        description="Define a new academic year for your college."
        size="md"
      >
        <form onSubmit={handleCreateSubmit} className="space-y-4">
          {createError && <Alert variant="error">{createError}</Alert>}
          <Input
            label="Academic Year Code"
            placeholder="e.g. AY-2026-27"
            value={newCode}
            onChange={(e) => setNewCode(e.target.value)}
            required
          />
          <Input
            label="Academic Year Name"
            placeholder="e.g. Academic Year 2026–2027"
            value={newName}
            onChange={(e) => setNewName(e.target.value)}
            required
          />
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Start Date"
              type="date"
              value={newStartDate}
              onChange={(e) => setNewStartDate(e.target.value)}
              required
            />
            <Input
              label="End Date"
              type="date"
              min={createMinimum || undefined}
              value={newEndDate}
              onChange={(e) => setNewEndDate(e.target.value)}
              disabled={!newStartDate}
              error={createDateError}
              helperText={createMinimum ? `Earliest End Date: ${createMinimum}` : 'Select a Start Date first.'}
              required
            />
          </div>
          <label className="flex items-center gap-2 text-sm text-slate-700 dark:text-slate-300 cursor-pointer">
            <input
              type="checkbox"
              checked={newSetAsCurrent}
              onChange={(e) => setNewSetAsCurrent(e.target.checked)}
              className="rounded border-slate-300 text-blue-600 focus:ring-blue-500"
            />
            <span>Set as current academic year</span>
          </label>
          <div className="flex justify-end gap-2 pt-2">
            <Button
              type="button"
              variant="secondary"
              onClick={() => setCreateOpen(false)}
              disabled={createMutation.isPending}
            >
              Cancel
            </Button>
            <Button type="submit" disabled={feedback.busy || Boolean(feedback.reconciliationMessage) || createMutation.isPending}>
              {createMutation.isPending ? 'Creating...' : 'Create Academic Year'}
            </Button>
          </div>
        </form>
      </Modal>

      {/* Academic Year Details Panel Modal */}
      <Modal
        formFeedback={feedback}
        isOpen={selectedId !== null}
        onClose={() => setSelectedId(null)}
        title={detail ? `Academic Year — ${detail.code}` : 'Academic Year Details'}
        description="Inspect details and perform eligible lifecycle actions."
        size="lg"
      >
        {detailLoading ? (
          <div className="py-8 flex justify-center">
            <LoadingSpinner text="Loading academic year details..." />
          </div>
        ) : detailIsError || !detail ? (
          <ErrorState
            title="Unable to load academic year details"
            message={getAcademicYearErrorMessage(detailError, 'Failed to fetch details.')}
            onRetry={() => refetchDetail()}
          />
        ) : (
          <div className="space-y-5">
            {detailErrorMsg && <Alert variant="error">{detailErrorMsg}</Alert>}

            <div className="flex flex-wrap items-center gap-2">
              <StatusBadge
                variant={detail.status === 'ACTIVE' ? 'success' : 'neutral'}
                label={detail.status}
              />
              {detail.current && <StatusBadge variant="success" label="Current Academic Year" />}
              {detail.hasOperationalReferences && (
                <span className="inline-flex items-center gap-1 rounded-full bg-amber-100 dark:bg-amber-950/60 px-2.5 py-0.5 text-xs font-medium text-amber-800 dark:text-amber-300">
                  <Lock className="h-3 w-3" />
                  Referenced by Batches / Enrollments (Code Locked)
                </span>
              )}
            </div>

            {detail.status === 'CLOSED' && (
              <Alert variant="info">
                This academic year is closed ({detail.closedAt ?? 'archived'}). Closed years are
                read-only and cannot be reopened or set as current.
              </Alert>
            )}

            <form onSubmit={handleUpdateSubmit} className="space-y-4">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <Input
                  label="Code"
                  value={editCode}
                  onChange={(e) => setEditCode(e.target.value)}
                  disabled={detail.status === 'CLOSED' || detail.hasOperationalReferences}
                  required
                />
                <Input
                  label="Name"
                  value={editName}
                  onChange={(e) => setEditName(e.target.value)}
                  disabled={detail.status === 'CLOSED'}
                  required
                />
              </div>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <Input
                  label="Start Date"
                  type="date"
                  value={editStartDate}
                  onChange={(e) => setEditStartDate(e.target.value)}
                  disabled={detail.status === 'CLOSED'}
                  required
                />
                <Input
                  label="End Date"
                  type="date"
                  min={editMinimum || undefined}
                  value={editEndDate}
                  onChange={(e) => setEditEndDate(e.target.value)}
                  disabled={detail.status === 'CLOSED' || !editStartDate}
                  error={editDateError}
                  helperText={savedDatesAreShort && !editDatesChanged
                    ? 'The saved range can stay as-is. Changing either date requires at least one calendar year.'
                    : editMinimum ? `Earliest End Date: ${editMinimum}` : undefined}
                  required
                />
              </div>

              {detail.status === 'ACTIVE' && savedDatesAreShort && editDatesChanged && (
                <Button
                  type="button"
                  variant="secondary"
                  onClick={() => {
                    setEditStartDate(detail.startDate);
                    setEditEndDate(detail.endDate);
                  }}
                >
                  Restore saved dates
                </Button>
              )}

              {detail.status === 'ACTIVE' && (
                <div className="flex flex-wrap items-center justify-between gap-3 pt-2 border-t border-slate-200 dark:border-slate-800">
                  <div className="flex flex-wrap items-center gap-2">
                    {!detail.current && (
                      <Button
                        type="button"
                        variant="secondary"
                        disabled={anyDetailMutating}
                        onClick={handleSetCurrent}
                      >
                        <Star className="h-4 w-4 mr-1.5" />
                        Set as Current
                      </Button>
                    )}

                    {!detail.current ? (
                      confirmClose ? (
                        <div className="flex items-center gap-2">
                          <Button
                            type="button"
                            variant="danger"
                            disabled={anyDetailMutating}
                            onClick={handleCloseYear}
                          >
                            Confirm Close
                          </Button>
                          <Button
                            type="button"
                            variant="secondary"
                            disabled={anyDetailMutating}
                            onClick={() => setConfirmClose(false)}
                          >
                            Cancel
                          </Button>
                        </div>
                      ) : (
                        <Button
                          type="button"
                          variant="secondary"
                          disabled={anyDetailMutating}
                          onClick={() => setConfirmClose(true)}
                        >
                          Close Academic Year
                        </Button>
                      )
                    ) : (
                      <span className="text-xs text-slate-500 dark:text-slate-400">
                        Set another year as current before closing this year.
                      </span>
                    )}
                  </div>

                  <Button type="submit" disabled={feedback.busy || Boolean(feedback.reconciliationMessage) || anyDetailMutating}>
                    {updateMutation.isPending ? 'Saving...' : 'Save Changes'}
                  </Button>
                </div>
              )}
            </form>
          </div>
        )}
      </Modal>
    </PageContainer>
  );
};
