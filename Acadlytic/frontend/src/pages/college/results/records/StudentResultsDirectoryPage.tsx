import React, { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, Input, LoadingSpinner, Select } from '@/components/ui';
import { Card, CardBody } from '@/components/results/ResultCard';
import {
  FeatureUnavailableState,
  ResultStatusBadge,
} from '@/components/results/ResultStatusBadge';
import { useCourseDetail, useCourses, useCurriculumDetail } from '@/hooks/useAcademic';
import { useCourseBatches } from '@/hooks/useBatchSectionMentor';
import { useStudentResultDirectory } from '@/hooks/useResultRecords';
import { isApiError } from '@/services/api';
import { isResultFeatureDisabledError } from '@/services/resultService';

const PAGE_SIZE = 20;

export const StudentResultsDirectoryPage: React.FC = () => {
  const [courseId, setCourseId] = useState<string>('');
  const [batchId, setBatchId] = useState<string>('');
  const [semesterId, setSemesterId] = useState<string>('');
  const [search, setSearch] = useState<string>('');
  const [page, setPage] = useState<number>(0);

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

  const filterParams = useMemo(
    () => ({
      courseId: courseId ? Number(courseId) : undefined,
      batchId: batchId ? Number(batchId) : undefined,
      semesterId: semesterId ? Number(semesterId) : undefined,
      search: search.trim() || undefined,
      page,
      size: PAGE_SIZE,
    }),
    [courseId, batchId, semesterId, search, page]
  );

  const directoryQuery = useStudentResultDirectory(filterParams);

  const handleClearFilters = () => {
    setCourseId('');
    setBatchId('');
    setSemesterId('');
    setSearch('');
    setPage(0);
  };

  if (isResultFeatureDisabledError(directoryQuery.error)) {
    return (
      <PageContainer
        title="Student Results"
        breadcrumbs={[
          { label: 'Result Records', href: '/college/results/records/students' },
          { label: 'Student Results' },
        ]}
      >
        <FeatureUnavailableState
          title="Result Records Not Enabled"
          detail="Phase 09 result records endpoints (app.results.records.enabled) are currently disabled."
        />
      </PageContainer>
    );
  }

  if (isApiError(directoryQuery.error) && directoryQuery.error.status === 403) {
    return (
      <PageContainer
        title="Student Results"
        breadcrumbs={[
          { label: 'Result Records', href: '/college/results/records/students' },
          { label: 'Student Results' },
        ]}
      >
        <Alert variant="error" title="Access Denied">
          <p className="text-sm">
            You are not authorized to view tenant student result records. Only approved College
            Owners and College Administrators may access result records.
          </p>
        </Alert>
      </PageContainer>
    );
  }

  const courses = coursesQuery.data?.content ?? [];
  const batches = batchesQuery.data?.content ?? [];
  const semesters = curriculumDetailQuery.data?.semesters ?? [];
  const items = directoryQuery.data?.items ?? [];
  const totalElements = directoryQuery.data?.totalElements ?? 0;
  const totalPages = totalElements > 0 ? Math.ceil(totalElements / PAGE_SIZE) : 1;
  const startIndex = totalElements === 0 ? 0 : page * PAGE_SIZE + 1;
  const endIndex = Math.min((page + 1) * PAGE_SIZE, totalElements);

  return (
    <PageContainer
      title="Student Results"
      subtitle="Read-only directory of authoritative processed student enrollments and policy-configured academic metrics."
      breadcrumbs={[
        { label: 'Result Records', href: '/college/results/records/students' },
        { label: 'Student Results' },
      ]}
    >
      {/* Supported BE-97-04 Filters */}
      <Card>
        <CardBody>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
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
                Batch
              </label>
              <Select
                aria-label="Batch"
                value={batchId}
                onChange={(e) => {
                  setBatchId(e.target.value);
                  setPage(0);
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
        </CardBody>
      </Card>

      {/* Directory Table */}
      <Card>
        <CardBody className="space-y-4">
          {directoryQuery.isError ? (
            <Alert variant="error" title="Failed to Load Student Results">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <p className="text-sm">
                  {directoryQuery.error instanceof Error
                    ? directoryQuery.error.message
                    : 'Unable to load student result records.'}
                </p>
                <Button variant="secondary" size="sm" onClick={() => directoryQuery.refetch()}>
                  Retry
                </Button>
              </div>
            </Alert>
          ) : directoryQuery.isLoading ? (
            <div className="flex justify-center py-10">
              <LoadingSpinner />
            </div>
          ) : items.length === 0 ? (
            <div className="py-10 text-center">
              <p className="text-sm font-medium text-content-primary">
                No processed student result records match the selected filters.
              </p>
              <p className="mt-1 text-xs text-content-secondary">
                Only processed enrollments appear here; staged or unvalidated candidates are
                excluded.
              </p>
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-line text-sm">
                <thead className="bg-subtle">
                  <tr>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Student ID
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Hall Ticket
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Student
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Course / Batch
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Processed Semesters
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Configured Metrics
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Finality
                    </th>
                    <th className="px-3 py-2 text-right text-xs font-semibold text-content-secondary">
                      Action
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {items.map((row) => (
                    <tr key={row.enrollmentId} className="hover:bg-subtle/40">
                      <td className="px-3 py-2.5 font-mono text-xs text-content-primary">
                        {row.studentCode}
                      </td>
                      <td className="px-3 py-2.5 font-mono text-xs font-semibold text-content-primary">
                        {row.hallTicketNumber}
                      </td>
                      <td className="px-3 py-2.5 font-medium text-content-primary">
                        {row.fullName}
                      </td>
                      <td className="px-3 py-2.5 text-content-secondary">
                        {row.courseCode} · {row.batchCode}
                      </td>
                      <td className="px-3 py-2.5 text-content-secondary">
                        {row.processedSemesterCount} sem(s) (Latest: Sem {row.latestSemesterNumber})
                      </td>
                      <td className="px-3 py-2.5 font-mono text-xs text-content-primary">
                        {row.metrics.length === 0
                          ? '—'
                          : row.metrics
                              .map((m) => `${m.metricCode}: ${m.value.text}`)
                              .join(' · ')}
                      </td>
                      <td className="px-3 py-2.5">
                        <div className="flex flex-wrap items-center gap-1.5">
                          <ResultStatusBadge status={row.latestFinalityState} />
                          {row.hasPendingDiscrepancy && (
                            <ResultStatusBadge
                              status="REVIEW_REQUIRED"
                              label="Pending Review"
                            />
                          )}
                        </div>
                      </td>
                      <td className="px-3 py-2.5 text-right">
                        <Link
                          to={`/college/results/records/students/${row.enrollmentId}`}
                          className="text-xs font-semibold text-primary hover:underline"
                        >
                          View Results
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
