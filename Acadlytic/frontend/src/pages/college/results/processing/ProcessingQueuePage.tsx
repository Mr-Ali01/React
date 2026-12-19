import React, { useEffect, useMemo, useState } from 'react';
import Swal from 'sweetalert2';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, Input, LoadingSpinner, Select } from '@/components/ui';
import { Card, CardBody } from '@/components/results/ResultCard';
import {
  FeatureUnavailableState,
  ResultStatusBadge,
} from '@/components/results/ResultStatusBadge';
import { useCourseDetail, useCourses, useCurriculumDetail } from '@/hooks/useAcademic';
import { useAcademicYears } from '@/hooks/useAcademicYears';
import { useCourseBatches } from '@/hooks/useBatchSectionMentor';
import {
  useConfirmProcessing,
  useEligiblePartitions,
  usePreviewProcessing,
} from '@/hooks/useResultProcessing';
import { useExamContexts, usePublicationReleases } from '@/hooks/useResults';
import { isApiError } from '@/services/api';
import { generateIdempotencyKey, isResultFeatureDisabledError } from '@/services/resultService';
import type {
  ProcessingConfirmCommand,
  ProcessingConfirmResult,
  ProcessingPartitionSelectionItem,
  ProcessingPreviewResult,
} from '@/types/resultProcessing';
import type { ReadinessQueueRowView, ReadinessState } from '@/types/resultValidation';
import {
  partitionSelectionKey,
  ProcessingPreviewView,
} from './ProcessingPreviewView';

const PAGE_SIZE = 20;

export function isRowSelectableForProcessing(row: ReadinessQueueRowView): boolean {
  return (
    row.readinessState === 'READY_FOR_PROCESSING' &&
    row.confirmedRevision > 0 &&
    Boolean(row.validationDigest) &&
    Boolean(row.dependencyDigest)
  );
}

export const ProcessingQueuePage: React.FC = () => {
  const [academicYearId, setAcademicYearId] = useState<string>('');
  const [courseId, setCourseId] = useState<string>('');
  const [batchId, setBatchId] = useState<string>('');
  const [semesterId, setSemesterId] = useState<string>('');
  const [examContextId, setExamContextId] = useState<string>('');
  const [publicationReleaseId, setPublicationReleaseId] = useState<string>('');
  const [readinessState, setReadinessState] = useState<string>('READY_FOR_PROCESSING');
  const [search, setSearch] = useState<string>('');
  const [page, setPage] = useState<number>(0);

  const [selectedMap, setSelectedMap] = useState<Record<string, ReadinessQueueRowView>>({});
  const [selectScope, setSelectScope] = useState<'PAGE' | 'CLEAR_PAGE' | 'CLEAR_ALL'>('PAGE');

  const [previewState, setPreviewState] = useState<{
    preview: ProcessingPreviewResult;
    selectionItems: ProcessingPartitionSelectionItem[];
    idempotencyKey: string;
    confirmResult: ProcessingConfirmResult | null;
  } | null>(null);

  const academicYearsQuery = useAcademicYears();
  const coursesQuery = useCourses({ size: 100 });
  const batchesQuery = useCourseBatches(
    courseId ? { courseId: Number(courseId), size: 100 } : { size: 100 }
  );
  const courseDetailQuery = useCourseDetail(courseId ? Number(courseId) : 0);
  const defaultCurriculumId =
    courseDetailQuery.data?.curricula.find((c) => c.status === 'PUBLISHED')?.id ??
    courseDetailQuery.data?.curricula[0]?.id ??
    0;
  const curriculumDetailQuery = useCurriculumDetail(defaultCurriculumId);
  const examContextsQuery = useExamContexts();
  const releasesQuery = usePublicationReleases(
    examContextId ? Number(examContextId) : undefined
  );

  const filterParams = useMemo(
    () => ({
      readinessState: (readinessState || undefined) as ReadinessState | undefined,
      academicYearId: academicYearId ? Number(academicYearId) : undefined,
      courseId: courseId ? Number(courseId) : undefined,
      batchId: batchId ? Number(batchId) : undefined,
      semesterId: semesterId ? Number(semesterId) : undefined,
      examContextId: examContextId ? Number(examContextId) : undefined,
      publicationReleaseId: publicationReleaseId ? Number(publicationReleaseId) : undefined,
      search: search.trim() || undefined,
      page,
      size: PAGE_SIZE,
    }),
    [
      readinessState,
      academicYearId,
      courseId,
      batchId,
      semesterId,
      examContextId,
      publicationReleaseId,
      search,
      page,
    ]
  );

  const queueQuery = useEligiblePartitions(filterParams);
  const previewMutation = usePreviewProcessing();
  const confirmMutation = useConfirmProcessing();

  // Prune any selected row that reappears on the current page with non-selectable state or changed digests
  useEffect(() => {
    const items = queueQuery.data?.items;
    if (!items || items.length === 0) return;
    setSelectedMap((prev) => {
      let changed = false;
      const next = { ...prev };
      for (const row of items) {
        const key = partitionSelectionKey(row.candidateId, row.partitionKey);
        const existing = next[key];
        if (!existing) continue;
        if (!isRowSelectableForProcessing(row)) {
          delete next[key];
          changed = true;
        } else if (
          existing.confirmedRevision !== row.confirmedRevision ||
          existing.currentCorrectionRevision !== row.currentCorrectionRevision ||
          existing.validationDigest !== row.validationDigest ||
          existing.dependencyDigest !== row.dependencyDigest
        ) {
          next[key] = row;
          changed = true;
        }
      }
      return changed ? next : prev;
    });
  }, [queueQuery.data?.items]);

  const clearSelectionOnScopeChange = () => {
    setSelectedMap({});
    setPage(0);
  };

  const handleClearFilters = () => {
    setAcademicYearId('');
    setCourseId('');
    setBatchId('');
    setSemesterId('');
    setExamContextId('');
    setPublicationReleaseId('');
    setReadinessState('READY_FOR_PROCESSING');
    setSearch('');
    clearSelectionOnScopeChange();
  };

  const items = queueQuery.data?.items ?? [];
  const totalElements = queueQuery.data?.totalElements ?? 0;
  const currentPageSelectable = useMemo(
    () => items.filter(isRowSelectableForProcessing),
    [items]
  );
  const allCurrentPageSelected =
    currentPageSelectable.length > 0 &&
    currentPageSelectable.every(
      (r) => Boolean(selectedMap[partitionSelectionKey(r.candidateId, r.partitionKey)])
    );

  const selectedList = useMemo(() => Object.values(selectedMap), [selectedMap]);

  const toggleRow = (row: ReadinessQueueRowView) => {
    if (!isRowSelectableForProcessing(row)) return;
    const key = partitionSelectionKey(row.candidateId, row.partitionKey);
    setSelectedMap((prev) => {
      const next = { ...prev };
      if (next[key]) {
        delete next[key];
      } else {
        next[key] = row;
      }
      return next;
    });
  };

  const toggleCurrentPageAll = () => {
    if (currentPageSelectable.length === 0) return;
    setSelectedMap((prev) => {
      const next = { ...prev };
      if (allCurrentPageSelected) {
        for (const r of currentPageSelectable) {
          delete next[partitionSelectionKey(r.candidateId, r.partitionKey)];
        }
      } else {
        for (const r of currentPageSelectable) {
          next[partitionSelectionKey(r.candidateId, r.partitionKey)] = r;
        }
      }
      return next;
    });
  };

  const handleSelectScopeChange = (value: 'PAGE' | 'CLEAR_PAGE' | 'CLEAR_ALL') => {
    setSelectScope(value);
    if (value === 'PAGE') {
      setSelectedMap((prev) => {
        const next = { ...prev };
        for (const r of currentPageSelectable) {
          next[partitionSelectionKey(r.candidateId, r.partitionKey)] = r;
        }
        return next;
      });
    } else if (value === 'CLEAR_PAGE') {
      setSelectedMap((prev) => {
        const next = { ...prev };
        for (const r of items) {
          delete next[partitionSelectionKey(r.candidateId, r.partitionKey)];
        }
        return next;
      });
    } else {
      setSelectedMap({});
    }
  };

  const buildSelectionItems = (): ProcessingPartitionSelectionItem[] =>
    selectedList.map((row) => ({
      candidateId: row.candidateId,
      partitionKey: row.partitionKey,
      expectedCandidateRevision: row.confirmedRevision,
      expectedCorrectionRevision: row.currentCorrectionRevision,
      expectedValidationDigest: row.validationDigest ?? '',
      expectedDependencyDigest: row.dependencyDigest ?? '',
    }));

  const handleOpenPreview = async () => {
    const selectionItems = buildSelectionItems();
    if (selectionItems.length === 0) return;
    try {
      const preview = await previewMutation.mutateAsync({ partitions: selectionItems });
      setPreviewState({
        preview,
        selectionItems,
        idempotencyKey: generateIdempotencyKey('proc'),
        confirmResult: null,
      });
    } catch (err: unknown) {
      await Swal.fire({
        icon: 'error',
        title: 'Preview Failed',
        text: err instanceof Error ? err.message : 'Unable to generate processing preview.',
      });
    }
  };

  const handleRefreshPreview = async () => {
    if (!previewState) return;
    const preview = await previewMutation.mutateAsync({
      partitions: previewState.selectionItems,
    });
    setPreviewState({
      preview,
      selectionItems: previewState.selectionItems,
      idempotencyKey: generateIdempotencyKey('proc'),
      confirmResult: null,
    });
  };

  const handleConfirmProcessing = async (command: ProcessingConfirmCommand) => {
    const res = await confirmMutation.mutateAsync(command);
    setPreviewState((prev) => (prev ? { ...prev, confirmResult: res } : prev));
    if (res.request.status === 'COMPLETED') {
      setSelectedMap({});
    }
    return res;
  };

  if (isResultFeatureDisabledError(queueQuery.error)) {
    return (
      <PageContainer
        title="Processing Queue"
        breadcrumbs={[
          { label: 'Result Processing', href: '/college/results/processing' },
          { label: 'Processing Queue' },
        ]}
      >
        <FeatureUnavailableState
          title="Result Processing Not Enabled"
          detail="Phase 09 result processing endpoints (app.results.processing.enabled) are currently disabled."
        />
      </PageContainer>
    );
  }

  if (isApiError(queueQuery.error) && queueQuery.error.status === 403) {
    return (
      <PageContainer
        title="Processing Queue"
        breadcrumbs={[
          { label: 'Result Processing', href: '/college/results/processing' },
          { label: 'Processing Queue' },
        ]}
      >
        <Alert variant="error" title="Access Denied">
          <p className="text-sm">
            You are not authorized to access tenant result processing. Only approved College Owners
            and College Administrators may process results.
          </p>
        </Alert>
      </PageContainer>
    );
  }

  if (previewState) {
    return (
      <ProcessingPreviewView
        preview={previewState.preview}
        selectionItems={previewState.selectionItems}
        selectedRowsByKey={selectedMap}
        idempotencyKey={previewState.idempotencyKey}
        isRefreshing={previewMutation.isPending}
        isConfirming={confirmMutation.isPending}
        confirmResult={previewState.confirmResult}
        onBackToQueue={() => setPreviewState(null)}
        onRefreshPreview={handleRefreshPreview}
        onConfirm={handleConfirmProcessing}
      />
    );
  }

  const academicYears = academicYearsQuery.data?.content ?? [];
  const courses = coursesQuery.data?.content ?? [];
  const batches = batchesQuery.data?.content ?? [];
  const courseSemesters = curriculumDetailQuery.data?.semesters ?? [];
  const examContexts = examContextsQuery.data ?? [];
  const releases = releasesQuery.data ?? [];

  const totalPages = totalElements > 0 ? Math.ceil(totalElements / PAGE_SIZE) : 1;
  const startIndex = totalElements === 0 ? 0 : page * PAGE_SIZE + 1;
  const endIndex = Math.min((page + 1) * PAGE_SIZE, totalElements);

  return (
    <PageContainer
      title="Processing Queue"
      subtitle="Filter validated partitions, select eligible READY_FOR_PROCESSING items, and generate a server-verified processing preview."
      breadcrumbs={[
        { label: 'Result Processing', href: '/college/results/processing' },
        { label: 'Processing Queue' },
      ]}
    >
      {/* Filters */}
      <Card>
        <CardBody className="space-y-4">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <div>
              <label className="mb-1 block text-xs font-medium text-content-secondary">
                Academic Year
              </label>
              <Select
                aria-label="Academic Year"
                value={academicYearId}
                onChange={(e) => {
                  setAcademicYearId(e.target.value);
                  clearSelectionOnScopeChange();
                }}
                options={[
                  { value: '', label: 'All Academic Years' },
                  ...academicYears.map((ay) => ({
                    value: String(ay.id),
                    label: ay.name ?? ay.code ?? String(ay.id),
                  })),
                ]}
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-content-secondary">
                Course
              </label>
              <Select
                aria-label="Course"
                value={courseId}
                onChange={(e) => {
                  setCourseId(e.target.value);
                  setBatchId('');
                  setSemesterId('');
                  clearSelectionOnScopeChange();
                }}
                options={[
                  { value: '', label: 'All Courses' },
                  ...courses.map((c) => ({
                    value: String(c.id),
                    label: c.code ? `${c.code} — ${c.name}` : c.name,
                  })),
                ]}
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-content-secondary">
                Batch
              </label>
              <Select
                aria-label="Batch"
                value={batchId}
                onChange={(e) => {
                  setBatchId(e.target.value);
                  clearSelectionOnScopeChange();
                }}
                options={[
                  { value: '', label: 'All Batches' },
                  ...batches.map((b) => ({
                    value: String(b.id),
                    label: b.name,
                  })),
                ]}
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-content-secondary">
                Semester
              </label>
              <Select
                aria-label="Semester"
                value={semesterId}
                onChange={(e) => {
                  setSemesterId(e.target.value);
                  clearSelectionOnScopeChange();
                }}
                options={[
                  { value: '', label: 'All Semesters' },
                  ...courseSemesters.map((s) => ({
                    value: String(s.id),
                    label: `Semester ${s.semesterNumber}`,
                  })),
                ]}
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-content-secondary">
                Examination Context
              </label>
              <Select
                aria-label="Examination Context"
                value={examContextId}
                onChange={(e) => {
                  setExamContextId(e.target.value);
                  setPublicationReleaseId('');
                  clearSelectionOnScopeChange();
                }}
                options={[
                  { value: '', label: 'All Examination Contexts' },
                  ...examContexts.map((ec) => ({
                    value: String(ec.id),
                    label: ec.sessionCode,
                  })),
                ]}
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-content-secondary">
                Publication Release
              </label>
              <Select
                aria-label="Publication Release"
                value={publicationReleaseId}
                onChange={(e) => {
                  setPublicationReleaseId(e.target.value);
                  clearSelectionOnScopeChange();
                }}
                options={[
                  { value: '', label: 'All Releases' },
                  ...releases.map((rel) => ({
                    value: String(rel.id),
                    label: `${rel.releaseCode} (${rel.coverageKind})`,
                  })),
                ]}
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-content-secondary">
                Readiness Status
              </label>
              <Select
                aria-label="Readiness Status"
                value={readinessState}
                onChange={(e) => {
                  setReadinessState(e.target.value);
                  clearSelectionOnScopeChange();
                }}
                options={[
                  { value: 'READY_FOR_PROCESSING', label: 'Ready for Processing' },
                  { value: 'NOT_READY', label: 'Not Ready (Blocked)' },
                  { value: 'STALE', label: 'Stale' },
                ]}
              />
            </div>

            <div className="flex items-end gap-2">
              <div className="flex-1">
                <label className="mb-1 block text-xs font-medium text-content-secondary">
                  Search student / Hall Ticket
                </label>
                <Input
                  aria-label="Search student or Hall Ticket"
                  value={search}
                  onChange={(e) => {
                    setSearch(e.target.value);
                    setPage(0);
                  }}
                  placeholder="Search student / Hall Ticket"
                />
              </div>
              <Button variant="secondary" onClick={handleClearFilters}>
                Clear filters
              </Button>
            </div>
          </div>
        </CardBody>
      </Card>

      {/* Selection Bar */}
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-line bg-surface px-4 py-3">
        <div className="flex flex-wrap items-center gap-4">
          <span className="text-sm font-semibold text-primary">
            {selectedList.length} partition(s) selected
          </span>
          <div className="flex items-center gap-2">
            <span className="text-xs text-content-secondary">Select scope:</span>
            <Select
              aria-label="Select scope"
              value={selectScope}
              onChange={(e) =>
                handleSelectScopeChange(
                  e.target.value as 'PAGE' | 'CLEAR_PAGE' | 'CLEAR_ALL'
                )
              }
              options={[
                { value: 'PAGE', label: 'Select this page' },
                { value: 'CLEAR_PAGE', label: 'Clear this page' },
                { value: 'CLEAR_ALL', label: 'Clear all selected' },
              ]}
            />
          </div>
        </div>
        <Button
          variant="primary"
          onClick={handleOpenPreview}
          disabled={selectedList.length === 0 || previewMutation.isPending}
        >
          {previewMutation.isPending ? 'Generating Preview…' : 'Preview Processing'}
        </Button>
      </div>

      {/* Queue Table */}
      <Card>
        <CardBody className="space-y-4">
          {queueQuery.isError ? (
            <Alert variant="error" title="Failed to Load Processing Queue">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <p className="text-sm">
                  {queueQuery.error instanceof Error
                    ? queueQuery.error.message
                    : 'Unable to fetch eligible partitions.'}
                </p>
                <Button variant="secondary" size="sm" onClick={() => queueQuery.refetch()}>
                  Retry
                </Button>
              </div>
            </Alert>
          ) : queueQuery.isLoading ? (
            <div className="flex justify-center py-10">
              <LoadingSpinner />
            </div>
          ) : items.length === 0 ? (
            <div className="py-10 text-center">
              <p className="text-sm font-medium text-content-primary">
                No partitions match the selected filters.
              </p>
              <p className="mt-1 text-xs text-content-secondary">
                Resolve blocked or stale partitions in Validation &amp; Correction or adjust your
                filter criteria.
              </p>
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-line text-sm">
                <thead className="bg-subtle">
                  <tr>
                    <th className="w-10 px-3 py-2 text-left">
                      <input
                        type="checkbox"
                        aria-label="Select all ready partitions on page"
                        checked={allCurrentPageSelected}
                        onChange={toggleCurrentPageAll}
                        disabled={currentPageSelectable.length === 0}
                        className="h-4 w-4 rounded border-line text-primary focus:ring-primary disabled:opacity-40"
                      />
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Student Code / ID
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Student
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Partition
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Examination
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Release / Policy
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Revisions
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Status
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {items.map((row) => {
                    const key = partitionSelectionKey(row.candidateId, row.partitionKey);
                    const selectable = isRowSelectableForProcessing(row);
                    const checked = Boolean(selectedMap[key]);
                    return (
                      <tr key={key} className="hover:bg-subtle/40">
                        <td className="px-3 py-2.5">
                          <input
                            type="checkbox"
                            aria-label={`Select C-${row.candidateId} ${row.partitionKey}`}
                            checked={checked}
                            onChange={() => toggleRow(row)}
                            disabled={!selectable}
                            title={
                              selectable
                                ? 'Select for processing preview'
                                : 'Blocked, stale, or unvalidated partitions cannot be selected for processing'
                            }
                            className="h-4 w-4 rounded border-line text-primary focus:ring-primary disabled:cursor-not-allowed disabled:opacity-40"
                          />
                        </td>
                        <td className="px-3 py-2.5 font-mono text-xs text-content-primary">
                          {row.studentCode ?? row.sourceRef ?? `C-${row.candidateId}`}
                        </td>
                        <td className="px-3 py-2.5 font-medium text-content-primary">
                          {row.studentName ?? '—'}
                        </td>
                        <td className="px-3 py-2.5 font-mono text-xs text-content-secondary">
                          C-{row.candidateId} · {row.partitionKey}
                        </td>
                        <td className="px-3 py-2.5 text-content-secondary">
                          {row.examSessionCode ?? '—'}
                        </td>
                        <td className="px-3 py-2.5 text-content-secondary">
                          {[row.releaseCode, row.policyName].filter(Boolean).join(' · ') || '—'}
                        </td>
                        <td className="px-3 py-2.5 font-mono text-xs text-content-secondary">
                          Cand {row.confirmedRevision} · Corr {row.currentCorrectionRevision}
                        </td>
                        <td className="px-3 py-2.5">
                          <ResultStatusBadge
                            status={row.readinessState ?? 'UNVALIDATED'}
                            label={
                              row.readinessState === 'READY_FOR_PROCESSING'
                                ? 'Ready'
                                : row.readinessState ?? 'Unvalidated'
                            }
                          />
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}

          {/* Pagination Footer */}
          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line pt-3 text-xs text-content-secondary">
            <span>
              Only validated ready partitions are selectable. Resolve blocked or stale records in
              Validation &amp; Correction.
            </span>
            <div className="flex items-center gap-3">
              <span>
                {startIndex}–{endIndex} of {totalElements}
              </span>
              <div className="flex items-center gap-1">
                <Button
                  variant="secondary"
                  size="sm"
                  onClick={() => setPage((p) => Math.max(0, p - 1))}
                  disabled={page === 0 || queueQuery.isLoading}
                >
                  Previous
                </Button>
                <span className="px-2 font-medium text-content-primary">
                  Page {page + 1} of {totalPages}
                </span>
                <Button
                  variant="secondary"
                  size="sm"
                  onClick={() => setPage((p) => p + 1)}
                  disabled={page + 1 >= totalPages || queueQuery.isLoading}
                >
                  Next
                </Button>
              </div>
            </div>
          </div>
        </CardBody>
      </Card>
    </PageContainer>
  );
};
