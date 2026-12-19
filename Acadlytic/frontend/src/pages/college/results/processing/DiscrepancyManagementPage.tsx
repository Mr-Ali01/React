import React, { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { Info } from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, Input, LoadingSpinner, Select } from '@/components/ui';
import { Card, CardBody } from '@/components/results/ResultCard';
import {
  FeatureUnavailableState,
  ResultStatusBadge,
} from '@/components/results/ResultStatusBadge';
import { useCourseDetail, useCourses, useCurriculumDetail } from '@/hooks/useAcademic';
import { useDiscrepancyQueue } from '@/hooks/useResultProcessing';
import { isApiError } from '@/services/api';
import { isResultFeatureDisabledError } from '@/services/resultService';
import type { DiscrepancyState } from '@/types/resultProcessing';

const PAGE_SIZE = 20;

export const DiscrepancyManagementPage: React.FC = () => {
  const [discrepancyState, setDiscrepancyState] = useState<string>('');
  const [courseId, setCourseId] = useState<string>('');
  const [semesterId, setSemesterId] = useState<string>('');
  const [reviewableOnly, setReviewableOnly] = useState<boolean>(false);
  const [search, setSearch] = useState<string>('');
  const [page, setPage] = useState<number>(0);

  const coursesQuery = useCourses({ size: 100 });
  const courseDetailQuery = useCourseDetail(courseId ? Number(courseId) : 0);
  const defaultCurriculumId =
    courseDetailQuery.data?.curricula.find((c) => c.status === 'PUBLISHED')?.id ??
    courseDetailQuery.data?.curricula[0]?.id ??
    0;
  const curriculumDetailQuery = useCurriculumDetail(defaultCurriculumId);

  const filterParams = useMemo(
    () => ({
      discrepancyState: (discrepancyState || undefined) as DiscrepancyState | undefined,
      courseId: courseId ? Number(courseId) : undefined,
      semesterId: semesterId ? Number(semesterId) : undefined,
      reviewableOnly: reviewableOnly ? true : undefined,
      search: search.trim() || undefined,
      page,
      size: PAGE_SIZE,
    }),
    [discrepancyState, courseId, semesterId, reviewableOnly, search, page]
  );

  const queueQuery = useDiscrepancyQueue(filterParams);

  const handleClearFilters = () => {
    setDiscrepancyState('');
    setCourseId('');
    setSemesterId('');
    setReviewableOnly(false);
    setSearch('');
    setPage(0);
  };

  if (isResultFeatureDisabledError(queueQuery.error)) {
    return (
      <PageContainer
        title="Discrepancy Management"
        breadcrumbs={[
          { label: 'Result Processing', href: '/college/results/processing' },
          { label: 'Discrepancy Management' },
        ]}
      >
        <FeatureUnavailableState
          title="Result Processing Not Enabled"
          detail="Phase 09 result processing and discrepancy endpoints (app.results.processing.enabled) are currently disabled."
        />
      </PageContainer>
    );
  }

  if (isApiError(queueQuery.error) && queueQuery.error.status === 403) {
    return (
      <PageContainer
        title="Discrepancy Management"
        breadcrumbs={[
          { label: 'Result Processing', href: '/college/results/processing' },
          { label: 'Discrepancy Management' },
        ]}
      >
        <Alert variant="error" title="Access Denied">
          <p className="text-sm">
            You are not authorized to access tenant discrepancy management. Only approved College
            Owners and College Administrators may review discrepancies.
          </p>
        </Alert>
      </PageContainer>
    );
  }

  const courses = coursesQuery.data?.content ?? [];
  const semesters = curriculumDetailQuery.data?.semesters ?? [];
  const items = queueQuery.data?.items ?? [];
  const totalElements = queueQuery.data?.totalElements ?? 0;
  const totalPages = totalElements > 0 ? Math.ceil(totalElements / PAGE_SIZE) : 1;
  const startIndex = totalElements === 0 ? 0 : page * PAGE_SIZE + 1;
  const endIndex = Math.min((page + 1) * PAGE_SIZE, totalElements);

  return (
    <PageContainer
      title="Discrepancy Management"
      subtitle="Inspect policy-reviewable discrepancies versus mandatory integrity blockers across authoritative revisions."
      breadcrumbs={[
        { label: 'Result Processing', href: '/college/results/processing' },
        { label: 'Discrepancy Management' },
      ]}
    >
      {/* Supported BE-97-02 Filters */}
      <Card>
        <CardBody className="space-y-4">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <div>
              <label className="mb-1 block text-xs font-medium text-content-secondary">
                Discrepancy State
              </label>
              <Select
                aria-label="Discrepancy State"
                value={discrepancyState}
                onChange={(e) => {
                  setDiscrepancyState(e.target.value);
                  setPage(0);
                }}
                options={[
                  { value: '', label: 'All States' },
                  { value: 'REVIEW_REQUIRED', label: 'Review Required' },
                  { value: 'BLOCKED', label: 'Blocked' },
                  { value: 'ACCEPTABLE', label: 'Acceptable' },
                  { value: 'RESOLVED', label: 'Resolved' },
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
                  setSemesterId('');
                  setPage(0);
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
                Semester
              </label>
              <Select
                aria-label="Semester"
                value={semesterId}
                onChange={(e) => {
                  setSemesterId(e.target.value);
                  setPage(0);
                }}
                options={[
                  { value: '', label: 'All Semesters' },
                  ...semesters.map((s) => ({
                    value: String(s.id),
                    label: `Semester ${s.semesterNumber}`,
                  })),
                ]}
              />
            </div>

            <div className="flex items-end gap-2">
              <div className="flex-1">
                <label className="mb-1 block text-xs font-medium text-content-secondary">
                  Search Student / Hall Ticket
                </label>
                <Input
                  aria-label="Search student or hall ticket"
                  value={search}
                  onChange={(e) => {
                    setSearch(e.target.value);
                    setPage(0);
                  }}
                  placeholder="Search student or hall ticket"
                />
              </div>
              <Button variant="secondary" onClick={handleClearFilters}>
                Clear filters
              </Button>
            </div>
          </div>

          <label className="inline-flex cursor-pointer items-center gap-2 text-xs font-medium text-content-primary">
            <input
              type="checkbox"
              checked={reviewableOnly}
              onChange={(e) => {
                setReviewableOnly(e.target.checked);
                setPage(0);
              }}
              className="h-4 w-4 rounded border-line text-primary focus:ring-primary"
            />
            <span>Reviewable only (exclude mandatory blockers, superseded, and historical revisions)</span>
          </label>
        </CardBody>
      </Card>

      {/* Governance Notice */}
      <div className="flex items-center gap-2 rounded-lg border border-sky-500/30 bg-sky-500/10 px-4 py-3 text-sm text-sky-800 dark:text-sky-200">
        <Info className="h-4 w-4 shrink-0" />
        <span>
          Only policy-permitted REVIEW_REQUIRED discrepancies on effective revisions can be
          resolved. Mandatory integrity blockers cannot be bypassed.
        </span>
      </div>

      {/* Discrepancy Queue Table */}
      <Card>
        <CardBody className="space-y-4">
          {queueQuery.isError ? (
            <Alert variant="error" title="Failed to Load Discrepancy Queue">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <p className="text-sm">
                  {queueQuery.error instanceof Error
                    ? queueQuery.error.message
                    : 'Unable to load discrepancy queue.'}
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
                No discrepancy revisions match the selected filters.
              </p>
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-line text-sm">
                <thead className="bg-subtle">
                  <tr>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Student
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Hall Ticket
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Course / Semester
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Context / Policy
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Attempt / Revision
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      State
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Reviewability
                    </th>
                    <th className="px-3 py-2 text-right text-xs font-semibold text-content-secondary">
                      Action
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {items.map((row) => (
                    <tr key={row.revisionId} className="hover:bg-subtle/40">
                      <td className="px-3 py-2.5">
                        <p className="font-medium text-content-primary">{row.fullName}</p>
                        <p className="font-mono text-xs text-content-secondary">
                          {row.studentCode}
                        </p>
                      </td>
                      <td className="px-3 py-2.5 font-mono text-xs font-semibold text-content-primary">
                        {row.hallTicketNumber}
                      </td>
                      <td className="px-3 py-2.5 text-content-secondary">
                        {row.courseCode} (Sem {row.semesterNumber})
                      </td>
                      <td className="px-3 py-2.5 text-xs text-content-secondary">
                        <p>{row.examSessionCode}</p>
                        <p>{row.policyName}</p>
                      </td>
                      <td className="px-3 py-2.5 font-mono text-xs text-content-secondary">
                        Att #{row.attemptId} · Rev #{row.revisionId}
                      </td>
                      <td className="px-3 py-2.5">
                        <ResultStatusBadge status={row.discrepancyState} />
                      </td>
                      <td className="px-3 py-2.5 text-xs">
                        {row.reviewable ? (
                          <span className="font-semibold text-emerald-600 dark:text-emerald-400">
                            Reviewable
                          </span>
                        ) : (
                          <div>
                            <span className="font-semibold text-rose-600 dark:text-rose-400">
                              Non-reviewable
                            </span>
                            {row.nonReviewableReason && (
                              <p className="mt-0.5 max-w-xs text-content-secondary">
                                {row.nonReviewableReason}
                              </p>
                            )}
                          </div>
                        )}
                      </td>
                      <td className="px-3 py-2.5 text-right">
                        <Link
                          to={`/college/results/processing/discrepancies/${row.revisionId}`}
                          className="text-xs font-semibold text-primary hover:underline"
                        >
                          View Detail
                        </Link>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          {/* Pagination Footer */}
          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line pt-3 text-xs text-content-secondary">
            <span>
              {startIndex}–{endIndex} of {totalElements}
            </span>
            <div className="flex items-center gap-2">
              <Button
                variant="secondary"
                size="sm"
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                disabled={page === 0}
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
                disabled={page + 1 >= totalPages}
              >
                Next
              </Button>
            </div>
          </div>
        </CardBody>
      </Card>
    </PageContainer>
  );
};
