import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { CheckCircle2, Clock, Eye, FileText, GraduationCap, Plus, RotateCcw, Search } from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { EmptyState, KpiCard, StatusBadge } from '@/components/dashboard';
import { Alert, Button, Card, ErrorState, Input, LoadingSpinner, Select } from '@/components/ui';
import { AdoptCourseModal } from '@/components/academic/AdoptCourseModal';
import {
  getAcademicErrorMessage,
  useAcademicSummary,
  useCourses,
} from '@/hooks/useAcademic';
import type { AcademicRecordStatus, CourseDegreeType } from '@/types/academic';

const DEGREE_FILTER_OPTIONS = [
  { value: '', label: 'All Degree Levels' },
  { value: 'UG', label: 'Undergraduate (UG)' },
  { value: 'PG', label: 'Postgraduate (PG)' },
  { value: 'DIPLOMA', label: 'Diploma' },
  { value: 'CERTIFICATE', label: 'Certificate' },
];

const STATUS_FILTER_OPTIONS = [
  { value: '', label: 'All Statuses' },
  { value: 'ACTIVE', label: 'Active' },
  { value: 'INACTIVE', label: 'Inactive' },
];

const DEGREE_LABELS: Record<CourseDegreeType, string> = {
  UG: 'Undergraduate',
  PG: 'Postgraduate',
  DIPLOMA: 'Diploma',
  CERTIFICATE: 'Certificate',
};

function formatDuration(semesters: number): string {
  if (semesters % 2 === 0 && semesters >= 2) {
    const years = semesters / 2;
    return `${semesters} Semesters (${years} ${years === 1 ? 'Year' : 'Years'})`;
  }
  return `${semesters} ${semesters === 1 ? 'Semester' : 'Semesters'}`;
}

export const CoursesManagementPage: React.FC = () => {
  const navigate = useNavigate();
  const [search, setSearch] = useState('');
  const [degreeType, setDegreeType] = useState<CourseDegreeType | ''>('');
  const [status, setStatus] = useState<AcademicRecordStatus | ''>('');
  const [page, setPage] = useState(0);
  const pageSize = 10;

  const { data: summary } = useAcademicSummary();
  const {
    data: coursesPage,
    isLoading,
    isError,
    error,
    refetch,
  } = useCourses({ search, degreeType, status, page, size: pageSize });

  const [adoptOpen, setAdoptOpen] = useState(false);
  const [bannerMsg, setBannerMsg] = useState<string | null>(null);

  const handleResetFilters = () => {
    setSearch('');
    setDegreeType('');
    setStatus('');
    setPage(0);
  };

  const courses = coursesPage?.content ?? [];
  const totalPages = coursesPage?.totalPages ?? 0;

  return (
    <PageContainer
      title="Courses"
      subtitle="Manage degree courses and their curriculum versions for your college."
      breadcrumbs={[
        { label: 'Academic Management' },
        { label: 'Courses' },
      ]}
      actions={
        <Button type="button" onClick={() => setAdoptOpen(true)}>
          <Plus className="h-4 w-4 mr-1.5" />
          Add Course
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

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
          <KpiCard
            label="Active Courses"
            value={summary ? String(summary.activeCoursesCount) : null}
            helperText="Courses currently offered"
            icon={CheckCircle2}
            tone="success"
          />
          <KpiCard
            label="Published Curricula"
            value={summary ? String(summary.publishedCurriculaCount) : null}
            helperText="Across all course versions"
            icon={FileText}
            tone="info"
          />
          <KpiCard
            label="Draft Curricula"
            value={summary ? String(summary.draftCurriculaCount) : null}
            helperText="In preparation"
            icon={GraduationCap}
            tone="primary"
          />
        </div>

        <Card>
          <div className="grid grid-cols-1 md:grid-cols-4 gap-3 items-end">
            <div className="md:col-span-2">
              <Input
                label="Search Courses"
                value={search}
                onChange={(e) => {
                  setSearch(e.target.value);
                  setPage(0);
                }}
                placeholder="Search by course name or code..."
                leadingIcon={<Search className="h-4 w-4" />}
              />
            </div>
            <Select
              label="Degree Level"
              options={DEGREE_FILTER_OPTIONS}
              value={degreeType}
              onChange={(e) => {
                setDegreeType(e.target.value as CourseDegreeType | '');
                setPage(0);
              }}
            />
            <div className="flex items-end gap-2">
              <div className="flex-1">
                <Select
                  label="Status"
                  options={STATUS_FILTER_OPTIONS}
                  value={status}
                  onChange={(e) => {
                    setStatus(e.target.value as AcademicRecordStatus | '');
                    setPage(0);
                  }}
                />
              </div>
              <Button
                type="button"
                variant="secondary"
                onClick={handleResetFilters}
                title="Clear Filters"
              >
                <RotateCcw className="h-4 w-4" />
              </Button>
            </div>
          </div>
        </Card>

        <Card title={`${coursesPage?.totalElements ?? 0} Courses Found`}>
          {isLoading ? (
            <div className="py-12 flex justify-center">
              <LoadingSpinner text="Loading courses..." />
            </div>
          ) : isError ? (
            <ErrorState
              message={getAcademicErrorMessage(error, 'Failed to load courses.')}
              onRetry={() => refetch()}
            />
          ) : courses.length === 0 ? (
            <EmptyState
              title="No courses found"
              description="Add a degree course to start configuring curriculum versions, semesters, and subjects."
              action={
                <Button type="button" onClick={() => setAdoptOpen(true)}>
                  Add Course
                </Button>
              }
            />
          ) : (
            <div className="space-y-4">
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead className="border-b border-line text-xs uppercase text-content-secondary">
                    <tr>
                      <th className="py-3 pr-4">Course</th>
                      <th className="py-3 pr-4">Origin &amp; University</th>
                      <th className="py-3 pr-4">Degree Level</th>
                      <th className="py-3 pr-4">Duration</th>
                      <th className="py-3 pr-4">Status</th>
                      <th className="py-3 text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-line">
                    {courses.map((course) => (
                      <tr key={course.id} className="hover:bg-subtle/40">
                        <td className="py-3 pr-4">
                          <div className="font-medium text-content-primary">{course.name}</div>
                          <div className="font-mono text-xs text-content-secondary">{course.code}</div>
                        </td>
                        <td className="py-3 pr-4">
                          {course.centralCourseId != null ? (
                            <div className="space-y-0.5">
                              <StatusBadge label="Adopted" variant="info" />
                              {course.sourceUniversityName && (
                                <div className="text-xs text-content-secondary">
                                  {course.sourceUniversityName}
                                  {course.sourceUniversityCode
                                    ? ` (${course.sourceUniversityCode})`
                                    : ''}
                                </div>
                              )}
                            </div>
                          ) : (
                            <StatusBadge label="Legacy" variant="neutral" />
                          )}
                        </td>
                        <td className="py-3 pr-4">
                          <StatusBadge label={DEGREE_LABELS[course.degreeType]} variant="info" />
                        </td>
                        <td className="py-3 pr-4 text-content-secondary">
                          <span className="inline-flex items-center gap-1.5 text-xs">
                            <Clock className="h-3.5 w-3.5" />
                            {formatDuration(course.durationSemesters)}
                          </span>
                        </td>
                        <td className="py-3 pr-4">
                          <StatusBadge
                            label={course.status}
                            variant={course.status === 'ACTIVE' ? 'success' : 'neutral'}
                          />
                        </td>
                        <td className="py-3 text-right">
                          <Button
                            type="button"
                            size="sm"
                            variant="secondary"
                            onClick={() => navigate(`/college/academic/courses/${course.id}`)}
                          >
                            <Eye className="h-3.5 w-3.5 mr-1.5" />
                            Manage
                          </Button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              <div className="flex items-center justify-between border-t border-line pt-3 text-xs text-content-secondary">
                <span>
                  Page {page + 1} of {Math.max(1, totalPages)} ({coursesPage?.totalElements ?? 0} total)
                </span>
                <div className="flex items-center gap-2">
                  <Button
                    type="button"
                    size="sm"
                    variant="secondary"
                    disabled={page === 0}
                    onClick={() => setPage((p) => Math.max(0, p - 1))}
                  >
                    Previous
                  </Button>
                  <Button
                    type="button"
                    size="sm"
                    variant="secondary"
                    disabled={page + 1 >= totalPages}
                    onClick={() => setPage((p) => p + 1)}
                  >
                    Next
                  </Button>
                </div>
              </div>
            </div>
          )}
        </Card>
      </div>

      <AdoptCourseModal
        isOpen={adoptOpen}
        onClose={() => setAdoptOpen(false)}
        existingCourses={courses}
        onAdopted={(adopted) => {
          setBannerMsg(`Adopted ${adopted.code} — ${adopted.name} with an initial DRAFT curriculum.`);
          navigate(`/college/academic/courses/${adopted.id}`);
        }}
        onManageExisting={(courseId) => navigate(`/college/academic/courses/${courseId}`)}
      />
    </PageContainer>
  );
};
