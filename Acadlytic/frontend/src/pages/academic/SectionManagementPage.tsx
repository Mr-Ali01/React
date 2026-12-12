import { requireSavedResponse, useFormFeedback } from '@/hooks/useFormFeedback';
import React, { useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  CheckCircle2,
  Eye,
  Layers,
  Plus,
  RotateCcw,
  Trash2,
  UserPlus,
  Users,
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
  getBatchSectionMentorError,
  useAllocateSectionMentor,
  useBatchSectionDetail,
  useBatchSections,
  useCloseSectionMentorAllocation,
  useCourseBatches,
  useCreateBatchSection,
  useDeleteBatchSection,
  useMentors,
  useSectionAllocations,
  useUpdateBatchSection,
} from '@/hooks/useBatchSectionMentor';
import type { BatchSectionStatus } from '@/types/batchSectionMentor';

const STATUS_OPTIONS = [
  { value: '', label: 'All Statuses' },
  { value: 'ACTIVE', label: 'Active' },
  { value: 'INACTIVE', label: 'Inactive' },
];

export const SectionManagementPage: React.FC = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const initialBatchId = searchParams.get('batchId') ?? '';

  const [batchFilter, setBatchFilter] = useState<string>(initialBatchId);
  const [statusFilter, setStatusFilter] = useState<BatchSectionStatus | ''>('');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const pageSize = 10;

  const { data: batchesPage } = useCourseBatches({ page: 0, size: 100 });
  const { data: mentorsPage } = useMentors({ status: 'ACTIVE', page: 0, size: 100 });
  const {
    data: sectionsPage,
    isLoading,
    isError,
    error,
    refetch,
  } = useBatchSections({
    batchId: batchFilter ? Number(batchFilter) : '',
    search,
    status: statusFilter,
    page,
    size: pageSize,
  });

  const [bannerMsg, setBannerMsg] = useState<string | null>(null);
  const [createOpen, setCreateOpen] = useState(false);
  const [selectedSectionId, setSelectedSectionId] = useState<number | null>(null);

  // Create form state
  const [newBatchId, setNewBatchId] = useState<string>(initialBatchId);
  const [newCode, setNewCode] = useState('');
  const [newName, setNewName] = useState('');
  const [newCapacity, setNewCapacity] = useState('60');
  const [createError, setCreateError] = useState<string | null>(null);

  // Detail state
  const {
    data: sectionDetail,
    isLoading: detailLoading,
    isError: detailIsError,
    error: detailError,
    refetch: refetchDetail,
  } = useBatchSectionDetail(selectedSectionId);
  const { data: allocations } = useSectionAllocations(selectedSectionId);

  const [editCode, setEditCode] = useState('');
  const [editName, setEditName] = useState('');
  const [editCapacity, setEditCapacity] = useState('');
  const [editStatus, setEditStatus] = useState<BatchSectionStatus>('ACTIVE');
  const [detailErrorMsg, setDetailErrorMsg] = useState<string | null>(null);
  const [confirmDelete, setConfirmDelete] = useState(false);

  // Mentor allocation form
  const [allocMentorId, setAllocMentorId] = useState('');
  const [allocRollStart, setAllocRollStart] = useState('1');
  const [allocRollEnd, setAllocRollEnd] = useState('');

  const createMutation = useCreateBatchSection();
  const updateMutation = useUpdateBatchSection();
  const deleteMutation = useDeleteBatchSection();
  const allocateMutation = useAllocateSectionMentor();
  const closeAllocMutation = useCloseSectionMentorAllocation();

  useEffect(() => {
    if (sectionDetail) {
      setEditCode(sectionDetail.code);
      setEditName(sectionDetail.name);
      setEditCapacity(String(sectionDetail.capacity));
      setEditStatus(sectionDetail.status);
      setAllocRollEnd(String(sectionDetail.capacity));
      setDetailErrorMsg(null);
      setConfirmDelete(false);
    }
  }, [sectionDetail]);

  const batchOptions = useMemo(
    () => [
      { value: '', label: 'All Batches' },
      ...(batchesPage?.content ?? []).map((b) => ({
        value: String(b.id),
        label: `${b.code} (${b.courseCode})`,
      })),
    ],
    [batchesPage]
  );

  const activeMentorOptions = useMemo(
    () => [
      { value: '', label: 'Select Mentor...' },
      ...(mentorsPage?.content ?? []).map((m) => ({
        value: String(m.id),
        label: `${m.staffCode} — ${m.fullName}`,
      })),
    ],
    [mentorsPage]
  );

  const items = sectionsPage?.content ?? [];
  const totalPages = sectionsPage?.totalPages ?? 0;
  const activeCount = items.filter((s) => s.status === 'ACTIVE').length;
  const totalCap = items.reduce((acc, s) => acc + s.capacity, 0);
  const totalStudents = items.reduce((acc, s) => acc + s.currentStrength, 0);

  const handleResetFilters = () => {
    setBatchFilter('');
    setStatusFilter('');
    setSearch('');
    setPage(0);
    setSearchParams({});
  };

  const feedback = useFormFeedback(createOpen || Boolean(selectedSectionId));

  const handleCreateSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setCreateError(null);
    const cap = Number(newCapacity);
    if (!newBatchId || !newCode.trim() || !newName.trim() || !Number.isInteger(cap) || cap < 1) {
      setCreateError('Batch, section code, name, and valid capacity (>= 1) are required.');
      return;
    }
    if (!feedback.begin()) return;
    try {
      const created = requireSavedResponse(await createMutation.mutateAsync({
        batchId: Number(newBatchId),
        payload: { code: newCode.trim(), name: newName.trim(), capacity: cap },
      }));
      await feedback.saved('Section created successfully', created.code);
      setCreateOpen(false);
    } catch (err) {
      const message = getBatchSectionMentorError(err, 'Failed to create section.');
      if (await feedback.failed(err, 'Unable to save section', message)) {
        setCreateError(message);
      }
    } finally {
      feedback.end();
    }
  };

  const handleUpdateSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!sectionDetail) return;
    setDetailErrorMsg(null);
    const cap = Number(editCapacity);
    if (!editCode.trim() || !editName.trim() || !Number.isInteger(cap) || cap < 1) {
      setDetailErrorMsg('Valid code, name, and capacity (>= 1) are required.');
      return;
    }
    if (!feedback.begin()) return;
    try {
      const updated = requireSavedResponse(await updateMutation.mutateAsync({
        sectionId: sectionDetail.id,
        payload: {
          code: editCode.trim(),
          name: editName.trim(),
          capacity: cap,
          status: editStatus,
          expectedVersion: sectionDetail.version,
        },
      }));
      await feedback.saved('Section updated successfully', updated.code);
      setSelectedSectionId(null);
    } catch (err) {
      const message = getBatchSectionMentorError(err, 'Failed to update section.');
      if (await feedback.failed(err, 'Unable to save section', message)) {
        setDetailErrorMsg(message);
      }
    } finally {
      feedback.end();
    }
  };

  const handleDeleteSection = async () => {
    if (!sectionDetail) return;
    setDetailErrorMsg(null);
    try {
      await deleteMutation.mutateAsync(sectionDetail.id);
      setSelectedSectionId(null);
      setBannerMsg(`Section ${sectionDetail.code} deleted.`);
    } catch (err) {
      setDetailErrorMsg(getBatchSectionMentorError(err, 'Failed to delete section.'));
    }
  };

  const handleAllocateMentor = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!sectionDetail) return;
    setDetailErrorMsg(null);
    const start = Number(allocRollStart);
    const end = Number(allocRollEnd);
    if (!allocMentorId || !Number.isInteger(start) || !Number.isInteger(end) || start < 1 || end < start) {
      setDetailErrorMsg('Select a mentor and valid non-overlapping roll range (start >= 1, end >= start).');
      return;
    }
    try {
      await allocateMutation.mutateAsync({
        sectionId: sectionDetail.id,
        payload: { mentorId: Number(allocMentorId), rollStart: start, rollEnd: end },
      });
      setAllocMentorId('');
      setBannerMsg(`Mentor allocated to roll range ${start}-${end}.`);
    } catch (err) {
      setDetailErrorMsg(getBatchSectionMentorError(err, 'Failed to allocate mentor.'));
    }
  };

  const handleCloseAllocation = async (allocationId: number, expectedVersion: number) => {
    if (!sectionDetail) return;
    setDetailErrorMsg(null);
    try {
      await closeAllocMutation.mutateAsync({
        sectionId: sectionDetail.id,
        allocationId,
        expectedVersion,
      });
      setBannerMsg('Mentor allocation closed and preserved in history.');
    } catch (err) {
      setDetailErrorMsg(getBatchSectionMentorError(err, 'Failed to close mentor allocation.'));
    }
  };

  const activeAllocations = (allocations ?? []).filter((a) => a.status === 'ACTIVE');
  const historicalAllocations = (allocations ?? []).filter((a) => a.status === 'INACTIVE');

  return (
    <PageContainer
      title="Section Management"
      subtitle="Configure optional or required batch sections, flexible capacity, and non-overlapping mentor roll ranges."
      breadcrumbs={[{ label: 'Academic Management' }, { label: 'Sections' }]}
      actions={
        <Button
          type="button"
          onClick={() => {
            setNewBatchId(batchFilter);
            setNewCode('');
            setNewName('');
            setNewCapacity('60');
            setCreateError(null);
            setCreateOpen(true);
          }}
        >
          <Plus className="h-4 w-4 mr-1.5" />
          Create Section
        </Button>
      }
    >
      <div className="space-y-6">
        {bannerMsg && (
          <Alert variant="success">
            <div className="flex items-center justify-between gap-2">
              <span>{bannerMsg}</span>
              <button type="button" onClick={() => setBannerMsg(null)} className="text-xs underline">
                Dismiss
              </button>
            </div>
          </Alert>
        )}

        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          <KpiCard
            label="Total Sections"
            value={String(sectionsPage?.totalElements ?? 0)}
            helperText="Matching current filter"
            icon={Layers}
            tone="info"
          />
          <KpiCard
            label="Active Sections (Page)"
            value={String(activeCount)}
            helperText="Open for placement"
            icon={CheckCircle2}
            tone="success"
          />
          <KpiCard
            label="Total Capacity (Page)"
            value={String(totalCap)}
            helperText="Configured section seats"
            icon={Users}
            tone="info"
          />
          <KpiCard
            label="Current Students (Page)"
            value={String(totalStudents)}
            helperText="Active enrolled students"
            icon={Users}
            tone="warning"
          />
        </div>

        <Card>
          <div className="p-4 grid grid-cols-1 md:grid-cols-4 gap-3 items-end border-b border-slate-200 dark:border-slate-800">
            <Input
              label="Search Sections"
              placeholder="Search by code or name..."
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(0);
              }}
            />
            <Select
              label="Batch"
              options={batchOptions}
              value={batchFilter}
              onChange={(e) => {
                const v = e.target.value;
                setBatchFilter(v);
                setPage(0);
                setSearchParams(v ? { batchId: v } : {});
              }}
            />
            <Select
              label="Status"
              options={STATUS_OPTIONS}
              value={statusFilter}
              onChange={(e) => {
                setStatusFilter(e.target.value as BatchSectionStatus | '');
                setPage(0);
              }}
            />
            <div className="flex justify-end">
              <Button type="button" variant="secondary" onClick={handleResetFilters}>
                <RotateCcw className="h-4 w-4 mr-1.5" />
                Reset
              </Button>
            </div>
          </div>

          {isLoading ? (
            <div className="p-10 flex justify-center">
              <LoadingSpinner text="Loading sections..." />
            </div>
          ) : isError ? (
            <div className="p-6">
              <ErrorState
                title="Unable to load sections"
                message={getBatchSectionMentorError(error, 'Failed to fetch sections.')}
                onRetry={() => refetch()}
              />
            </div>
          ) : items.length === 0 ? (
            <div className="p-6">
              <EmptyState
                title="No sections found"
                description="Sections are optional per batch. Create a section to organize students and mentor roll ranges."
              />
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-slate-200 dark:divide-slate-800 text-sm">
                <thead className="bg-slate-50 dark:bg-slate-900/50">
                  <tr>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Section</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Batch</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Capacity</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Current Students</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">
                      Mentor Assignment (Roll Range)
                    </th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Status</th>
                    <th className="px-4 py-3 text-right font-medium text-slate-600 dark:text-slate-300">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                  {items.map((sec) => (
                    <tr key={sec.id} className="hover:bg-slate-50/70 dark:hover:bg-slate-800/40">
                      <td className="px-4 py-3">
                        <div className="font-mono font-medium text-slate-900 dark:text-slate-100">{sec.code}</div>
                        <div className="text-xs text-slate-500">{sec.name}</div>
                      </td>
                      <td className="px-4 py-3 text-slate-700 dark:text-slate-300">
                        {sec.batchCode} ({sec.courseCode})
                      </td>
                      <td className="px-4 py-3 font-medium">{sec.capacity}</td>
                      <td className="px-4 py-3">{sec.currentStrength}</td>
                      <td className="px-4 py-3 text-xs text-slate-600 dark:text-slate-300">
                        {sec.activeMentorAllocations.length === 0 ? (
                          <span className="text-slate-400">Unassigned</span>
                        ) : (
                          sec.activeMentorAllocations
                            .map((a) => `${a.mentorFullName}: ${a.rollStart}–${a.rollEnd}`)
                            .join(' | ')
                        )}
                      </td>
                      <td className="px-4 py-3">
                        <StatusBadge
                          variant={sec.status === 'ACTIVE' ? 'success' : 'neutral'}
                          label={sec.status}
                        />
                      </td>
                      <td className="px-4 py-3 text-right">
                        <Button
                          type="button"
                          variant="secondary"
                          size="sm"
                          onClick={() => setSelectedSectionId(sec.id)}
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
                Page {page + 1} of {totalPages} ({sectionsPage?.totalElements ?? 0} total)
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

      {/* Create Section Modal */}
      <Modal
        formFeedback={feedback}
        isOpen={createOpen}
        onClose={() => setCreateOpen(false)}
        title="Create Section"
        description="Add a section under an active course batch."
        size="md"
      >
        <form onSubmit={handleCreateSubmit} className="space-y-4">
          {createError && <Alert variant="error">{createError}</Alert>}
          <Select
            label="Course Batch"
            options={[
              { value: '', label: 'Select Batch...' },
              ...(batchesPage?.content ?? [])
                .filter((b) => b.status === 'ACTIVE')
                .map((b) => ({
                  value: String(b.id),
                  label: `${b.code} — ${b.courseCode} (Remaining intake: ${Math.max(
                    0,
                    b.intakeCapacity - b.totalActiveSectionCapacity
                  )})`,
                })),
            ]}
            value={newBatchId}
            onChange={(e) => setNewBatchId(e.target.value)}
            required
          />
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Section Code"
              placeholder="e.g. A"
              value={newCode}
              onChange={(e) => setNewCode(e.target.value)}
              required
            />
            <Input
              label="Section Capacity"
              type="number"
              min={1}
              value={newCapacity}
              onChange={(e) => setNewCapacity(e.target.value)}
              required
            />
          </div>
          <Input
            label="Section Name"
            placeholder="e.g. Section A"
            value={newName}
            onChange={(e) => setNewName(e.target.value)}
            required
          />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setCreateOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" disabled={feedback.busy || Boolean(feedback.reconciliationMessage) || createMutation.isPending}>
              {createMutation.isPending ? 'Creating...' : 'Create Section'}
            </Button>
          </div>
        </form>
      </Modal>

      {/* Section Details & Mentor Allocation Modal */}
      <Modal
        formFeedback={feedback}
        isOpen={selectedSectionId !== null}
        onClose={() => setSelectedSectionId(null)}
        title={sectionDetail ? `Section ${sectionDetail.code} — ${sectionDetail.batchCode}` : 'Section Details'}
        description="Edit section capacity/status and manage non-overlapping mentor roll number ranges."
        size="lg"
      >
        {detailLoading ? (
          <div className="py-8 flex justify-center">
            <LoadingSpinner text="Loading section details..." />
          </div>
        ) : detailIsError || !sectionDetail ? (
          <ErrorState
            title="Unable to load section details"
            message={getBatchSectionMentorError(detailError, 'Failed to fetch section details.')}
            onRetry={() => refetchDetail()}
          />
        ) : (
          <div className="space-y-6">
            {detailErrorMsg && <Alert variant="error">{detailErrorMsg}</Alert>}

            <form onSubmit={handleUpdateSubmit} className="space-y-4">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <Input
                  label="Section Code"
                  value={editCode}
                  onChange={(e) => setEditCode(e.target.value)}
                  required
                />
                <Input
                  label="Section Name"
                  value={editName}
                  onChange={(e) => setEditName(e.target.value)}
                  required
                />
              </div>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <Input
                  label="Section Capacity"
                  type="number"
                  min={1}
                  value={editCapacity}
                  onChange={(e) => setEditCapacity(e.target.value)}
                  required
                />
                <Select
                  label="Status"
                  options={[
                    { value: 'ACTIVE', label: 'Active' },
                    { value: 'INACTIVE', label: 'Inactive' },
                  ]}
                  value={editStatus}
                  onChange={(e) => setEditStatus(e.target.value as BatchSectionStatus)}
                />
              </div>
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  {!sectionDetail.hasOperationalReferences &&
                    (confirmDelete ? (
                      <div className="flex items-center gap-2">
                        <Button
                          type="button"
                          variant="danger"
                          size="sm"
                          onClick={handleDeleteSection}
                          disabled={deleteMutation.isPending}
                        >
                          Confirm Delete
                        </Button>
                        <Button
                          type="button"
                          variant="secondary"
                          size="sm"
                          onClick={() => setConfirmDelete(false)}
                        >
                          Cancel
                        </Button>
                      </div>
                    ) : (
                      <Button
                        type="button"
                        variant="secondary"
                        size="sm"
                        onClick={() => setConfirmDelete(true)}
                      >
                        <Trash2 className="h-3.5 w-3.5 mr-1" />
                        Delete Unused Section
                      </Button>
                    ))}
                </div>
                <Button type="submit" disabled={feedback.busy || Boolean(feedback.reconciliationMessage) || updateMutation.isPending}>
                  {updateMutation.isPending ? 'Saving...' : 'Save Section'}
                </Button>
              </div>
            </form>

            {/* Mentor Assignment Section */}
            <div className="border-t border-slate-200 dark:border-slate-800 pt-4 space-y-4">
              <h4 className="text-sm font-semibold text-slate-900 dark:text-slate-100">
                Mentor Assignment (Roll Number Logic)
              </h4>

              {activeAllocations.length === 0 ? (
                <p className="text-xs text-slate-500">No active mentor allocations for this section.</p>
              ) : (
                <div className="space-y-2">
                  {activeAllocations.map((a) => (
                    <div
                      key={a.id}
                      className="flex items-center justify-between rounded-lg border border-slate-200 dark:border-slate-800 px-3 py-2 text-sm"
                    >
                      <div>
                        <span className="font-medium">{a.mentorFullName}</span>{' '}
                        <span className="text-xs text-slate-500">({a.mentorStaffCode})</span>
                        <div className="text-xs text-slate-500">
                          Roll Numbers: {a.rollStart} – {a.rollEnd}
                        </div>
                      </div>
                      <Button
                        type="button"
                        variant="secondary"
                        size="sm"
                        disabled={closeAllocMutation.isPending}
                        onClick={() => handleCloseAllocation(a.id, a.version)}
                      >
                        Close Allocation
                      </Button>
                    </div>
                  ))}
                </div>
              )}

              {sectionDetail.status === 'ACTIVE' && (
                <form
                  onSubmit={handleAllocateMentor}
                  className="rounded-lg bg-slate-50 dark:bg-slate-900/50 p-3 space-y-3"
                >
                  <div className="text-xs font-medium text-slate-700 dark:text-slate-300">
                    Add Mentor Allocation
                  </div>
                  <div className="grid grid-cols-1 sm:grid-cols-4 gap-2 items-end">
                    <div className="sm:col-span-2">
                      <Select
                        label="Mentor"
                        options={activeMentorOptions}
                        value={allocMentorId}
                        onChange={(e) => setAllocMentorId(e.target.value)}
                        required
                      />
                    </div>
                    <Input
                      label="Roll Start"
                      type="number"
                      min={1}
                      value={allocRollStart}
                      onChange={(e) => setAllocRollStart(e.target.value)}
                      required
                    />
                    <Input
                      label="Roll End"
                      type="number"
                      min={1}
                      value={allocRollEnd}
                      onChange={(e) => setAllocRollEnd(e.target.value)}
                      required
                    />
                  </div>
                  <div className="flex justify-end">
                    <Button type="submit" size="sm" disabled={feedback.busy || Boolean(feedback.reconciliationMessage) || allocateMutation.isPending}>
                      <UserPlus className="h-3.5 w-3.5 mr-1" />
                      {allocateMutation.isPending ? 'Allocating...' : 'Allocate Mentor'}
                    </Button>
                  </div>
                </form>
              )}

              {historicalAllocations.length > 0 && (
                <div className="space-y-2 pt-2">
                  <div className="text-xs font-medium text-slate-500 uppercase">
                    Historical Mentor Allocations ({historicalAllocations.length})
                  </div>
                  {historicalAllocations.map((h) => (
                    <div
                      key={h.id}
                      className="flex items-center justify-between rounded border border-dashed border-slate-200 dark:border-slate-800 px-3 py-1.5 text-xs text-slate-500"
                    >
                      <span>
                        {h.mentorFullName} ({h.mentorStaffCode}) — Rolls {h.rollStart}–{h.rollEnd}
                      </span>
                      <span>Closed {h.effectiveTo ?? ''}</span>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        )}
      </Modal>
    </PageContainer>
  );
};
