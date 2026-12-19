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
import { useAcademicYears } from '@/hooks/useAcademicYears';
import { useCourseBatches } from '@/hooks/useBatchSectionMentor';
import { useSemesterResultDirectory } from '@/hooks/useResultRecords';
import { useExamContexts, usePublicationReleases } from '@/hooks/useResults';
import { isApiError } from '@/services/api';
import { isResultFeatureDisabledError } from '@/services/resultService';

const PAGE_SIZE = 20;

export const SemesterResultsDirectoryPage: React.FC = () => {
  const [academicYearId, setAcademicYearId] = useState<string>('');
  const [courseId, setCourseId] = useState<string>('');
  const [batchId, setBatchId] = useState<string>('');
  const [semesterId, setSemesterId] = useState<string>('');
  const [examContextId, setExamContextId] = useState<string>('');
  const [publicationReleaseId, setPublicationReleaseId] = useState<string>('');
  const [search, setSearch] = useState<string>('');
  const [page, setPage] = useState<number>(0);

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
      academicYearId: academicYearId ? Number(academicYearId) : undefined,
      courseId: courseId ? Number(courseId) : undefined,
      batchId: batchId ? Number(batchId) : undefined,
      semesterId: semesterId ? Number(semesterId) : undefined,
      examContextId: examContextId ? Number(examContextId) : undefined,
      publicationReleaseId: publicationReleaseId
        ? Number(publicationReleaseId)
        : undefined,
      search: search.trim() || undefined,
      page,
      size: PAGE_SIZE,
    }),
    [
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

  const directoryQuery = useSemesterResultDirectory(filterParams);

  const handleClearFilters = () => {
    setAcademicYearId('');
    setCourseId('');
    setBatchId('');
    setSemesterId('');
    setExamContextId('');
    setPublicationReleaseId('');
    setSearch('');
    setPage(0);
  };

  if (isResultFeatureDisabledError(directoryQuery.error)) {
    return (
      <PageContainer
        title="Semester Results"
        breadcrumbs={[
          { label: 'Result Records', href: '/college/results/records/students' },
          { label: 'Semester Results' },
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
        title="Semester Results"
        breadcrumbs={[
          { label: 'Result Records', href: '/college/results/records/students' },
          { label: 'Semester Results' },
        ]}
      >
        <Alert variant="error" title="Access Denied">
          <p className="text-sm">
            You are not authorized to view tenant semester result records.
          </p>
        </Alert>
      </PageContainer>
    );
  }

  const academicYears = academicYearsQuery.data?.content ?? [];
  const courses = coursesQuery.data?.content ?? [];
  const batches = batchesQuery.data?.content ?? [];
  const semesters = curriculumDetailQuery.data?.semesters ?? [];
  const examContexts = examContextsQuery.data ?? [];
  const releases = releasesQuery.data ?? [];
  const items = directoryQuery.data?.items ?? [];
  const totalElements = directoryQuery.data?.totalElements ?? 0;
  const totalPages = totalElements > 0 ? Math.ceil(totalElements / PAGE_SIZE) : 1;
  const startIndex = totalElements === 0 ? 0 : page * PAGE_SIZE + 1;
  const endIndex = Math.min((page + 1) * PAGE_SIZE, totalElements);

  return (
    <PageContainer
      title="Semester Results"
      subtitle="Read-only semester-wise authoritative result directory across examination contexts and publication releases."
      breadcrumbs={[
        { label: 'Result Records', href: '/college/results/records/students' },
        { label: 'Semester Results' },
      ]}
    >
      {/* Supported BE-97-06 Filters */}
      <Card>
        <CardBody>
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
                  setPage(0);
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
                  setPage(0);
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
                  setPage(0);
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

            <div className="sm:col-span-2 flex items-end gap-2">
              <div className="flex-1">
                <label className="mb-1 block text-xs font-medium text-content-secondary">
                  Search Hall Ticket / Student
                </label>
                <Input
                  aria-label="Search hall ticket or student"
                  value={search}
                  onChange={(e) => {
                    setSearch(e.target.value);
                    setPage(0);
                  }}
                  placeholder="Search hall ticket or student"
                />
              </div>
              <Button variant="secondary" onClick={handleClearFilters}>
                Clear filters
              </Button>
            </div>
          </div>
        </CardBody>
      </Card>

      {/* Semester Results Table */}
      <Card>
        <CardBody className="space-y-4">
          {directoryQuery.isError ? (
            <Alert variant="error" title="Failed to Load Semester Results">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <p className="text-sm">
                  {directoryQuery.error instanceof Error
                    ? directoryQuery.error.message
                    : 'Unable to load semester result records.'}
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
                No semester result records match the selected filters.
              </p>
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-line text-sm">
                <thead className="bg-subtle">
                  <tr>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Hall Ticket
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Student
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Course / Sem
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Exam / Release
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
                    <tr
                      key={`${row.attemptId}-${row.revisionId}`}
                      className="hover:bg-subtle/40"
                    >
                      <td className="px-3 py-2.5 font-mono text-xs font-semibold text-content-primary">
                        {row.hallTicketNumber}
                      </td>
                      <td className="px-3 py-2.5">
                        <p className="font-medium text-content-primary">{row.fullName}</p>
                        <p className="font-mono text-xs text-content-secondary">
                          {row.studentCode}
                        </p>
                      </td>
                      <td className="px-3 py-2.5 text-content-secondary">
                        {row.courseCode} · Sem {row.semesterNumber}
                      </td>
                      <td className="px-3 py-2.5 text-xs text-content-secondary">
                        <p>
                          {row.sessionCode} ({row.examKind})
                        </p>
                        <p>
                          {row.publicationReleaseCode ?? '—'} · {row.coverageKind}
                        </p>
                      </td>
                      <td className="px-3 py-2.5 font-mono text-xs text-content-primary">
                        {row.metrics.length === 0
                          ? '—'
                          : row.metrics
                              .map((m) => `${m.metricCode}: ${m.value.text}`)
                              .join(' · ')}
                      </td>
                      <td className="px-3 py-2.5">
                        <ResultStatusBadge status={row.finalityState} />
                      </td>
                      <td className="px-3 py-2.5 text-right">
                        <Link
                          to={`/college/results/records/students/${row.enrollmentId}?semesterId=${row.semesterId}`}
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
