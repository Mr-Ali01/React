import React, { useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { CheckCircle2, Eye, FileText, RotateCcw, Upload, UserPlus, Users } from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { EmptyState, KpiCard, StatusBadge } from '@/components/dashboard';
import {
  Button,
  Card,
  ErrorState,
  Input,
  LoadingSpinner,
  Select,
} from '@/components/ui';
import { useCourses } from '@/hooks/useAcademic';
import { useBatchSections, useCourseBatches } from '@/hooks/useBatchSectionMentor';
import {
  getStudentErrorMessage,
  useStudentDirectory,
  useStudentSummary,
} from '@/hooks/useStudents';
import type { StudentLifecycleStatus } from '@/types/students';

const LIFECYCLE_OPTIONS = [
  { value: '', label: 'All Lifecycle Statuses' },
  { value: 'DRAFT', label: 'Draft' },
  { value: 'ADMITTED', label: 'Admitted' },
  { value: 'ACTIVE', label: 'Active' },
  { value: 'ON_HOLD', label: 'On Hold' },
  { value: 'DISCONTINUED', label: 'Discontinued' },
  { value: 'TRANSFERRED', label: 'Transferred' },
  { value: 'COMPLETED', label: 'Completed' },
];

export const StudentDirectoryPage: React.FC = () => {
  const navigate = useNavigate();
  const [search, setSearch] = useState('');
  const [courseId, setCourseId] = useState<string>('');
  const [batchId, setBatchId] = useState<string>('');
  const [sectionId, setSectionId] = useState<string>('');
  const [lifecycleStatus, setLifecycleStatus] = useState<StudentLifecycleStatus | ''>('');
  const [page, setPage] = useState(0);
  const pageSize = 10;

  const { data: summary } = useStudentSummary();
  const { data: coursesPage } = useCourses({ page: 0, size: 100 });
  const { data: batchesPage } = useCourseBatches({
    courseId: courseId ? Number(courseId) : '',
    page: 0,
    size: 100,
  });
  const { data: sectionsPage } = useBatchSections({
    batchId: batchId ? Number(batchId) : '',
    page: 0,
    size: 100,
  });

  const {
    data: studentsPage,
    isLoading,
    isError,
    error,
    refetch,
  } = useStudentDirectory({
    search,
    courseId: courseId ? Number(courseId) : '',
    batchId: batchId ? Number(batchId) : '',
    sectionId: sectionId ? Number(sectionId) : '',
    lifecycleStatus,
    page,
    size: pageSize,
  });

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

  const sectionOptions = useMemo(
    () => [
      { value: '', label: 'All Sections' },
      ...(sectionsPage?.content ?? []).map((s) => ({
        value: String(s.id),
        label: `${s.code} — ${s.batchCode}`,
      })),
    ],
    [sectionsPage]
  );

  const handleResetFilters = () => {
    setSearch('');
    setCourseId('');
    setBatchId('');
    setSectionId('');
    setLifecycleStatus('');
    setPage(0);
  };

  const items = studentsPage?.content ?? [];
  const totalPages = studentsPage?.totalPages ?? 0;

  return (
    <PageContainer
      title="Student Directory"
      subtitle="Search and inspect student profiles, Hall Ticket Numbers, and academic placements."
      breadcrumbs={[{ label: 'Students', href: '/college/students' }, { label: 'Student Directory' }]}
      actions={
        <div className="flex flex-wrap items-center gap-2">
          <Button
            type="button"
            variant="secondary"
            onClick={() => navigate('/college/students/import')}
          >
            <Upload className="h-4 w-4 mr-1.5" />
            Bulk Import
          </Button>
          <Button type="button" onClick={() => navigate('/college/students/register')}>
            <UserPlus className="h-4 w-4 mr-1.5" />
            Register Student
          </Button>
        </div>
      }
    >
      <div className="space-y-6">
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          <KpiCard
            label="Total Students"
            value={summary ? String(summary.totalStudents) : null}
            helperText="College student profiles"
            icon={Users}
            tone="info"
          />
          <KpiCard
            label="Active Students"
            value={summary ? String(summary.activeStudents) : null}
            helperText="Active student records"
            icon={CheckCircle2}
            tone="success"
          />
          <KpiCard
            label="Active Enrollments"
            value={summary ? String(summary.activeEnrollments) : null}
            helperText="Admitted, active, or on-hold"
            icon={Users}
            tone="info"
          />
          <KpiCard
            label="Draft Profiles"
            value={summary ? String(summary.draftStudents) : null}
            helperText={`${summary?.inactiveStudents ?? 0} inactive`}
            icon={FileText}
            tone="warning"
          />
        </div>

        <Card>
          <div className="p-4 grid grid-cols-1 md:grid-cols-6 gap-3 items-end border-b border-slate-200 dark:border-slate-800">
            <div className="md:col-span-2">
              <Input
                label="Search Students"
                placeholder="Search by name, Student ID, or Hall Ticket Number..."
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
              value={courseId}
              onChange={(e) => {
                setCourseId(e.target.value);
                setBatchId('');
                setSectionId('');
                setPage(0);
              }}
            />
            <Select
              label="Batch"
              options={batchOptions}
              value={batchId}
              onChange={(e) => {
                setBatchId(e.target.value);
                setSectionId('');
                setPage(0);
              }}
            />
            <Select
              label="Section"
              options={sectionOptions}
              value={sectionId}
              onChange={(e) => {
                setSectionId(e.target.value);
                setPage(0);
              }}
            />
            <div className="flex items-end gap-2">
              <div className="flex-1">
                <Select
                  label="Lifecycle Status"
                  options={LIFECYCLE_OPTIONS}
                  value={lifecycleStatus}
                  onChange={(e) => {
                    setLifecycleStatus(e.target.value as StudentLifecycleStatus | '');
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
              <LoadingSpinner text="Loading student directory..." />
            </div>
          ) : isError ? (
            <div className="p-6">
              <ErrorState
                title="Unable to load student directory"
                message={getStudentErrorMessage(error, 'Failed to fetch students.')}
                onRetry={() => refetch()}
              />
            </div>
          ) : items.length === 0 ? (
            <div className="p-6">
              <EmptyState
                title="No students found"
                description="No student profiles match the current filters. Student registration and bulk import workflows are unlocked in Modules 6.4 and 6.5."
              />
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-slate-200 dark:divide-slate-800 text-sm">
                <thead className="bg-slate-50 dark:bg-slate-900/50">
                  <tr>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Student ID</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Hall Ticket Number</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Student Name</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Course</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Batch</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Section</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Semester</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Contact</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Status</th>
                    <th className="px-4 py-3 text-right font-medium text-slate-600 dark:text-slate-300">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                  {items.map((s) => (
                    <tr key={s.id} className="hover:bg-slate-50/70 dark:hover:bg-slate-800/40">
                      <td className="px-4 py-3 font-mono font-medium text-slate-900 dark:text-slate-100">
                        {s.studentCode ?? 'Draft'}
                      </td>
                      <td className="px-4 py-3 font-mono text-slate-700 dark:text-slate-300">
                        {s.hallTicketNumber ?? '—'}
                      </td>
                      <td className="px-4 py-3 font-medium text-slate-900 dark:text-slate-100">{s.fullName}</td>
                      <td className="px-4 py-3 text-slate-700 dark:text-slate-300">{s.courseCode ?? '—'}</td>
                      <td className="px-4 py-3 text-slate-600 dark:text-slate-300">{s.batchCode ?? '—'}</td>
                      <td className="px-4 py-3 text-slate-600 dark:text-slate-300">{s.sectionCode ?? '—'}</td>
                      <td className="px-4 py-3 text-slate-600 dark:text-slate-300">
                        {s.currentSemesterNumber ? `Sem ${s.currentSemesterNumber}` : '—'}
                      </td>
                      <td className="px-4 py-3 text-xs text-slate-500">
                        <div>{s.phone ?? '—'}</div>
                        <div>{s.email ?? ''}</div>
                      </td>
                      <td className="px-4 py-3">
                        <StatusBadge
                          variant={
                            (s.lifecycleStatus ?? s.status) === 'ACTIVE'
                              ? 'success'
                              : (s.lifecycleStatus ?? s.status) === 'ON_HOLD'
                              ? 'warning'
                              : 'neutral'
                          }
                          label={s.lifecycleStatus ?? s.status}
                        />
                      </td>
                      <td className="px-4 py-3 text-right">
                        <Button
                          type="button"
                          variant="secondary"
                          size="sm"
                          onClick={() => navigate(`/college/students/${s.id}`)}
                        >
                          <Eye className="h-3.5 w-3.5 mr-1" />
                          View Profile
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
                Page {page + 1} of {totalPages} ({studentsPage?.totalElements ?? 0} total)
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
    </PageContainer>
  );
};
