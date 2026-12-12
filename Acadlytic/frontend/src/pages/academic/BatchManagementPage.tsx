import { requireSavedResponse, useFormFeedback } from '@/hooks/useFormFeedback';
import React, { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  CheckCircle2,
  Eye,
  GraduationCap,
  Layers,
  Lock,
  Plus,
  RotateCcw,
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
import { useCourseDetail, useCourses } from '@/hooks/useAcademic';
import { useAcademicYears } from '@/hooks/useAcademicYears';
import {
  getBatchSectionMentorError,
  useBatchSummary,
  useCloseCourseBatch,
  useCourseBatchDetail,
  useCourseBatches,
  useCreateCourseBatch,
  useUpdateCourseBatch,
} from '@/hooks/useBatchSectionMentor';
import type { CourseBatchStatus } from '@/types/batchSectionMentor';

const STATUS_FILTER_OPTIONS = [
  { value: '', label: 'All Statuses' },
  { value: 'ACTIVE', label: 'Active' },
  { value: 'CLOSED', label: 'Closed' },
];

function formatDuration(semesters: number): string {
  if (!semesters) return '—';
  if (semesters % 2 === 0 && semesters >= 2) {
    const years = semesters / 2;
    return `${years} ${years === 1 ? 'Year' : 'Years'} (${semesters} Sem)`;
  }
  return `${semesters} Sem`;
}

export const BatchManagementPage: React.FC = () => {
  const navigate = useNavigate();
  const [search, setSearch] = useState('');
  const [courseFilter, setCourseFilter] = useState<string>('');
  const [ayFilter, setAyFilter] = useState<string>('');
  const [statusFilter, setStatusFilter] = useState<CourseBatchStatus | ''>('');
  const [page, setPage] = useState(0);
  const pageSize = 10;

  const { data: summary } = useBatchSummary();
  const { data: coursesPage } = useCourses({ status: 'ACTIVE', page: 0, size: 100 });
  const { data: academicYearsPage } = useAcademicYears({ status: 'ACTIVE', page: 0, size: 100 });
  const {
    data: batchesPage,
    isLoading,
    isError,
    error,
    refetch,
  } = useCourseBatches({
    search,
    courseId: courseFilter ? Number(courseFilter) : '',
    academicYearId: ayFilter ? Number(ayFilter) : '',
    status: statusFilter,
    page,
    size: pageSize,
  });

  const [bannerMsg, setBannerMsg] = useState<string | null>(null);
  const [createOpen, setCreateOpen] = useState(false);
  const [selectedBatchId, setSelectedBatchId] = useState<number | null>(null);

  // Create form state
  const [newCourseId, setNewCourseId] = useState<string>('');
  const [newCurriculumId, setNewCurriculumId] = useState<string>('');
  const [newAcademicYearId, setNewAcademicYearId] = useState<string>('');
  const [newCode, setNewCode] = useState('');
  const [newName, setNewName] = useState('');
  const [newIntake, setNewIntake] = useState('60');
  const [newSectionRequired, setNewSectionRequired] = useState(false);
  const [createError, setCreateError] = useState<string | null>(null);

  const selectedCourseIdNum = newCourseId ? Number(newCourseId) : 0;
  const { data: selectedCourseDetail } = useCourseDetail(selectedCourseIdNum);

  const publishedCurriculaOptions = useMemo(() => {
    const published = (selectedCourseDetail?.curricula ?? []).filter(
      (c) => c.status === 'PUBLISHED'
    );
    return [
      { value: '', label: published.length ? 'Select Published Curriculum...' : 'No published curriculum available' },
      ...published.map((c) => ({
        value: String(c.id),
        label: `v${c.versionNumber} — ${c.versionLabel}`,
      })),
    ];
  }, [selectedCourseDetail]);

  // Detail/Edit state
  const {
    data: batchDetail,
    isLoading: detailLoading,
    isError: detailIsError,
    error: detailError,
    refetch: refetchDetail,
  } = useCourseBatchDetail(selectedBatchId);

  const [editCode, setEditCode] = useState('');
  const [editName, setEditName] = useState('');
  const [editIntake, setEditIntake] = useState('');
  const [editSectionRequired, setEditSectionRequired] = useState(false);
  const [detailErrorMsg, setDetailErrorMsg] = useState<string | null>(null);
  const [confirmClose, setConfirmClose] = useState(false);

  const createMutation = useCreateCourseBatch();
  const updateMutation = useUpdateCourseBatch();
  const closeMutation = useCloseCourseBatch();

  useEffect(() => {
    if (batchDetail) {
      setEditCode(batchDetail.code);
      setEditName(batchDetail.name);
      setEditIntake(String(batchDetail.intakeCapacity));
      setEditSectionRequired(batchDetail.sectionRequired);
      setDetailErrorMsg(null);
      setConfirmClose(false);
    }
  }, [batchDetail]);

  const courseOptions = useMemo(
    () => [
      { value: '', label: 'All Courses' },
      ...(coursesPage?.content ?? []).map((c) => ({
        value: String(c.id),
        label: `${c.code} — ${c.name}`,
      })),
    ],
    [coursesPage]
  );

  const ayOptions = useMemo(
    () => [
      { value: '', label: 'All Academic Years' },
      ...(academicYearsPage?.content ?? []).map((ay) => ({
        value: String(ay.id),
        label: `${ay.code}${ay.current ? ' (Current)' : ''}`,
      })),
    ],
    [academicYearsPage]
  );

  const handleResetFilters = () => {
    setSearch('');
    setCourseFilter('');
    setAyFilter('');
    setStatusFilter('');
    setPage(0);
  };

  const feedback = useFormFeedback(createOpen || Boolean(selectedBatchId));

  const handleCreateSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setCreateError(null);
    const intake = Number(newIntake);
    if (!newCourseId || !newCurriculumId || !newAcademicYearId || !newCode.trim() || !newName.trim()) {
      setCreateError('Course, published curriculum, academic year, batch code, and name are required.');
      return;
    }
    if (!Number.isInteger(intake) || intake < 1) {
      setCreateError('Intake capacity must be a positive integer.');
      return;
    }
    if (!feedback.begin()) return;
    try {
      const created = requireSavedResponse(await createMutation.mutateAsync({
        courseId: Number(newCourseId),
        curriculumId: Number(newCurriculumId),
        academicYearId: Number(newAcademicYearId),
        code: newCode.trim(),
        name: newName.trim(),
        intakeCapacity: intake,
        sectionRequired: newSectionRequired,
      }));
      await feedback.saved('Batch created successfully', created.code);
      setCreateOpen(false);
    } catch (err) {
      const message = getBatchSectionMentorError(err, 'Failed to create batch.');
      if (await feedback.failed(err, 'Unable to save batch', message)) {
        setCreateError(message);
      }
    } finally {
      feedback.end();
    }
  };

  const handleUpdateSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!batchDetail) return;
    setDetailErrorMsg(null);
    const intake = Number(editIntake);
    if (!editCode.trim() || !editName.trim() || !Number.isInteger(intake) || intake < 1) {
      setDetailErrorMsg('Valid batch code, name, and intake capacity are required.');
      return;
    }
    if (!feedback.begin()) return;
    try {
      const updated = requireSavedResponse(await updateMutation.mutateAsync({
        batchId: batchDetail.id,
        payload: {
          code: editCode.trim(),
          name: editName.trim(),
          intakeCapacity: intake,
          sectionRequired: editSectionRequired,
          expectedVersion: batchDetail.version,
        },
      }));
      await feedback.saved('Batch updated successfully', updated.code);
      setSelectedBatchId(null);
    } catch (err) {
      const message = getBatchSectionMentorError(err, 'Failed to update batch.');
      if (await feedback.failed(err, 'Unable to save batch', message)) {
        setDetailErrorMsg(message);
      }
    } finally {
      feedback.end();
    }
  };

  const handleCloseBatch = async () => {
    if (!batchDetail) return;
    setDetailErrorMsg(null);
    try {
      const closed = await closeMutation.mutateAsync({
        batchId: batchDetail.id,
        expectedVersion: batchDetail.version,
      });
      setConfirmClose(false);
      setBannerMsg(`Batch ${closed.code} has been closed.`);
    } catch (err) {
      setDetailErrorMsg(getBatchSectionMentorError(err, 'Failed to close batch.'));
    }
  };

  const items = batchesPage?.content ?? [];
  const totalPages = batchesPage?.totalPages ?? 0;

  return (
    <PageContainer
      title="Batch Management"
      subtitle="Manage course batches, pinned published curricula, academic years, and intake capacity."
      breadcrumbs={[{ label: 'Academic Management' }, { label: 'Batches' }]}
      actions={
        <Button
          type="button"
          onClick={() => {
            setNewCourseId('');
            setNewCurriculumId('');
            setNewAcademicYearId('');
            setNewCode('');
            setNewName('');
            setNewIntake('60');
            setNewSectionRequired(false);
            setCreateError(null);
            setCreateOpen(true);
          }}
        >
          <Plus className="h-4 w-4 mr-1.5" />
          Create Batch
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
            label="Total Batches"
            value={summary ? String(summary.totalBatches) : null}
            helperText="All course batches"
            icon={Layers}
            tone="info"
          />
          <KpiCard
            label="Active Batches"
            value={summary ? String(summary.activeBatches) : null}
            helperText="Currently running"
            icon={CheckCircle2}
            tone="success"
          />
          <KpiCard
            label="Total Courses"
            value={summary ? String(summary.totalCoursesWithBatches) : null}
            helperText="With at least one batch"
            icon={GraduationCap}
            tone="info"
          />
          <KpiCard
            label="Total Students"
            value={summary ? String(summary.totalStudents) : null}
            helperText="Across all batches"
            icon={Users}
            tone="warning"
          />
        </div>

        <Card>
          <div className="p-4 grid grid-cols-1 md:grid-cols-5 gap-3 items-end border-b border-slate-200 dark:border-slate-800">
            <div className="md:col-span-2">
              <Input
                label="Search Batches"
                placeholder="Search by batch code or name..."
                value={search}
                onChange={(e) => {
                  setSearch(e.target.value);
                  setPage(0);
                }}
              />
            </div>
            <Select
              label="Course"
              options={courseOptions}
              value={courseFilter}
              onChange={(e) => {
                setCourseFilter(e.target.value);
                setPage(0);
              }}
            />
            <Select
              label="Academic Year"
              options={ayOptions}
              value={ayFilter}
              onChange={(e) => {
                setAyFilter(e.target.value);
                setPage(0);
              }}
            />
            <div className="flex items-end gap-2">
              <div className="flex-1">
                <Select
                  label="Status"
                  options={STATUS_FILTER_OPTIONS}
                  value={statusFilter}
                  onChange={(e) => {
                    setStatusFilter(e.target.value as CourseBatchStatus | '');
                    setPage(0);
                  }}
                />
              </div>
              <Button type="button" variant="secondary" onClick={handleResetFilters} title="Reset filters">
                <RotateCcw className="h-4 w-4" />
              </Button>
            </div>
          </div>

          {isLoading ? (
            <div className="p-10 flex justify-center">
              <LoadingSpinner text="Loading course batches..." />
            </div>
          ) : isError ? (
            <div className="p-6">
              <ErrorState
                title="Unable to load batches"
                message={getBatchSectionMentorError(error, 'Failed to fetch batches.')}
                onRetry={() => refetch()}
              />
            </div>
          ) : items.length === 0 ? (
            <div className="p-6">
              <EmptyState
                title="No batches found"
                description="Create a course batch linked to an active academic year and published curriculum."
              />
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-slate-200 dark:divide-slate-800 text-sm">
                <thead className="bg-slate-50 dark:bg-slate-900/50">
                  <tr>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Batch</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Course</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Academic Year</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Duration</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Intake</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Active Sections</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Strength</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Status</th>
                    <th className="px-4 py-3 text-right font-medium text-slate-600 dark:text-slate-300">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                  {items.map((b) => (
                    <tr key={b.id} className="hover:bg-slate-50/70 dark:hover:bg-slate-800/40">
                      <td className="px-4 py-3">
                        <div className="font-mono font-medium text-slate-900 dark:text-slate-100">{b.code}</div>
                        <div className="text-xs text-slate-500">{b.name}</div>
                      </td>
                      <td className="px-4 py-3 text-slate-800 dark:text-slate-200">{b.courseCode}</td>
                      <td className="px-4 py-3 text-slate-600 dark:text-slate-300">{b.academicYearCode}</td>
                      <td className="px-4 py-3 text-slate-600 dark:text-slate-300">
                        {formatDuration(b.durationSemesters)}
                      </td>
                      <td className="px-4 py-3 font-medium">{b.intakeCapacity}</td>
                      <td className="px-4 py-3">{b.activeSectionCount}</td>
                      <td className="px-4 py-3">{b.currentStrength}</td>
                      <td className="px-4 py-3">
                        <StatusBadge
                          variant={b.status === 'ACTIVE' ? 'success' : 'neutral'}
                          label={b.status}
                        />
                      </td>
                      <td className="px-4 py-3 text-right">
                        <Button
                          type="button"
                          variant="secondary"
                          size="sm"
                          onClick={() => setSelectedBatchId(b.id)}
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
                Page {page + 1} of {totalPages} ({batchesPage?.totalElements ?? 0} total)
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

      {/* Create Batch Modal */}
      <Modal
        formFeedback={feedback}
        isOpen={createOpen}
        onClose={() => setCreateOpen(false)}
        title="Create Batch"
        description="Pin a new batch to an active course, academic year, and published curriculum."
        size="md"
      >
        <form onSubmit={handleCreateSubmit} className="space-y-4">
          {createError && <Alert variant="error">{createError}</Alert>}
          <Select
            label="Course"
            options={[
              { value: '', label: 'Select Course...' },
              ...(coursesPage?.content ?? []).map((c) => ({
                value: String(c.id),
                label: `${c.code} — ${c.name}`,
              })),
            ]}
            value={newCourseId}
            onChange={(e) => {
              setNewCourseId(e.target.value);
              setNewCurriculumId('');
            }}
            required
          />
          <Select
            label="Published Curriculum (Pinned)"
            options={publishedCurriculaOptions}
            value={newCurriculumId}
            onChange={(e) => setNewCurriculumId(e.target.value)}
            disabled={!newCourseId}
            required
          />
          <Select
            label="Admission Academic Year"
            options={[
              { value: '', label: 'Select Academic Year...' },
              ...(academicYearsPage?.content ?? []).map((ay) => ({
                value: String(ay.id),
                label: `${ay.code} — ${ay.name}`,
              })),
            ]}
            value={newAcademicYearId}
            onChange={(e) => setNewAcademicYearId(e.target.value)}
            required
          />
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Batch Code"
              placeholder="e.g. BCA-2026"
              value={newCode}
              onChange={(e) => setNewCode(e.target.value)}
              required
            />
            <Input
              label="Intake Capacity"
              type="number"
              min={1}
              value={newIntake}
              onChange={(e) => setNewIntake(e.target.value)}
              required
            />
          </div>
          <Input
            label="Batch Name"
            placeholder="e.g. BCA 2026-2029"
            value={newName}
            onChange={(e) => setNewName(e.target.value)}
            required
          />
          <label className="flex items-center gap-2 text-sm text-slate-700 dark:text-slate-300 cursor-pointer">
            <input
              type="checkbox"
              checked={newSectionRequired}
              onChange={(e) => setNewSectionRequired(e.target.checked)}
              className="rounded border-slate-300 text-blue-600 focus:ring-blue-500"
            />
            <span>Require section assignment on final student registration</span>
          </label>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setCreateOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" disabled={feedback.busy || Boolean(feedback.reconciliationMessage) || createMutation.isPending}>
              {createMutation.isPending ? 'Creating...' : 'Create Batch'}
            </Button>
          </div>
        </form>
      </Modal>

      {/* Batch Details Modal */}
      <Modal
        formFeedback={feedback}
        isOpen={selectedBatchId !== null}
        onClose={() => setSelectedBatchId(null)}
        title={batchDetail ? `Batch Details — ${batchDetail.code}` : 'Batch Details'}
        description="View pinned curriculum, intake insights, sections, and batch lifecycle."
        size="lg"
      >
        {detailLoading ? (
          <div className="py-8 flex justify-center">
            <LoadingSpinner text="Loading batch details..." />
          </div>
        ) : detailIsError || !batchDetail ? (
          <ErrorState
            title="Unable to load batch details"
            message={getBatchSectionMentorError(detailError, 'Failed to fetch batch details.')}
            onRetry={() => refetchDetail()}
          />
        ) : (
          <div className="space-y-5">
            {detailErrorMsg && <Alert variant="error">{detailErrorMsg}</Alert>}

            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex flex-wrap items-center gap-2">
                <StatusBadge
                  variant={batchDetail.status === 'ACTIVE' ? 'success' : 'neutral'}
                  label={batchDetail.status}
                />
                <StatusBadge
                  variant="info"
                  label={`Pinned Curriculum: v${batchDetail.curriculumVersionNumber} (${batchDetail.curriculumVersionLabel})`}
                />
                {batchDetail.hasOperationalReferences && (
                  <span className="inline-flex items-center gap-1 rounded-full bg-amber-100 dark:bg-amber-950/60 px-2.5 py-0.5 text-xs font-medium text-amber-800 dark:text-amber-300">
                    <Lock className="h-3 w-3" />
                    Code Locked (In Use)
                  </span>
                )}
              </div>
              <Button
                type="button"
                variant="secondary"
                size="sm"
                onClick={() => {
                  const id = batchDetail.id;
                  setSelectedBatchId(null);
                  navigate(`/college/academic/sections?batchId=${id}`);
                }}
              >
                Manage Sections ({batchDetail.activeSectionCount})
              </Button>
            </div>

            <div className="grid grid-cols-3 gap-3 rounded-lg border border-slate-200 dark:border-slate-800 p-3 text-center text-sm">
              <div>
                <div className="text-xs text-slate-500">Current Strength</div>
                <div className="text-lg font-semibold">
                  {batchDetail.currentStrength} / {batchDetail.intakeCapacity}
                </div>
              </div>
              <div>
                <div className="text-xs text-slate-500">Active Section Capacity</div>
                <div className="text-lg font-semibold">
                  {batchDetail.totalActiveSectionCapacity} / {batchDetail.intakeCapacity}
                </div>
              </div>
              <div>
                <div className="text-xs text-slate-500">Fill Rate</div>
                <div className="text-lg font-semibold">
                  {batchDetail.intakeCapacity > 0
                    ? `${Math.round((batchDetail.currentStrength / batchDetail.intakeCapacity) * 100)}%`
                    : '0%'}
                </div>
              </div>
            </div>

            <form onSubmit={handleUpdateSubmit} className="space-y-4">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <Input
                  label="Batch Code"
                  value={editCode}
                  onChange={(e) => setEditCode(e.target.value)}
                  disabled={batchDetail.status === 'CLOSED' || batchDetail.hasOperationalReferences}
                  required
                />
                <Input
                  label="Intake Capacity"
                  type="number"
                  min={1}
                  value={editIntake}
                  onChange={(e) => setEditIntake(e.target.value)}
                  disabled={batchDetail.status === 'CLOSED'}
                  required
                />
              </div>
              <Input
                label="Batch Name"
                value={editName}
                onChange={(e) => setEditName(e.target.value)}
                disabled={batchDetail.status === 'CLOSED'}
                required
              />
              <label className="flex items-center gap-2 text-sm text-slate-700 dark:text-slate-300">
                <input
                  type="checkbox"
                  checked={editSectionRequired}
                  onChange={(e) => setEditSectionRequired(e.target.checked)}
                  disabled={batchDetail.status === 'CLOSED'}
                  className="rounded border-slate-300 text-blue-600 focus:ring-blue-500"
                />
                <span>Require section assignment on final registration</span>
              </label>

              {batchDetail.status === 'ACTIVE' && (
                <div className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t border-slate-200 dark:border-slate-800">
                  <div>
                    {confirmClose ? (
                      <div className="flex items-center gap-2">
                        <Button
                          type="button"
                          variant="danger"
                          disabled={closeMutation.isPending}
                          onClick={handleCloseBatch}
                        >
                          Confirm Close Batch
                        </Button>
                        <Button
                          type="button"
                          variant="secondary"
                          onClick={() => setConfirmClose(false)}
                        >
                          Cancel
                        </Button>
                      </div>
                    ) : (
                      <Button
                        type="button"
                        variant="secondary"
                        onClick={() => setConfirmClose(true)}
                      >
                        Close Batch
                      </Button>
                    )}
                  </div>
                  <Button type="submit" disabled={feedback.busy || Boolean(feedback.reconciliationMessage) || updateMutation.isPending}>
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
