import React, { useMemo, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import {
  CheckCircle2,
  ChevronRight,
  Edit2,
  Eye,
  GraduationCap,
  Home,
  Layers,
  PauseCircle,
  Plus,
  Power,
  RotateCcw,
  Search,
  Trash2,
} from 'lucide-react';
import { clsx } from 'clsx';
import { PageContainer } from '@/components/layout/PageContainer';
import { EmptyState, KpiCard, StatusBadge } from '@/components/dashboard';
import { Alert, Button, Card, ErrorState, Input, LoadingSpinner, Select } from '@/components/ui';
import { CentralConfirmModal } from '@/components/central-academic/CentralConfirmModal';
import {
  CentralCourseFormModal,
  type CentralCourseFormValues,
} from '@/components/central-academic/CentralCourseFormModal';
import {
  DEGREE_TYPE_LABELS,
  formatSemestersDuration,
  getCentralAcademicErrorMessage,
  OFFERING_SCOPE_LABELS,
  RECORD_STATUS_LABELS,
} from '@/components/central-academic/centralAcademicLabels';
import {
  useCentralCourses,
  useCreateCentralCourse,
  useDeleteCentralCourse,
  useUniversities,
  useUpdateCentralCourse,
  useUpdateCentralCourseStatus,
} from '@/hooks/useCentralAcademic';
import type { AcademicRecordStatus, CourseDegreeType } from '@/types/academic';
import type { CentralCourseOfferingScope, CentralCourseResponse } from '@/types/centralAcademic';

const STATUS_TABS: Array<{ key: '' | AcademicRecordStatus; label: string }> = [
  { key: '', label: 'All Courses' },
  { key: 'ACTIVE', label: 'Active' },
  { key: 'INACTIVE', label: 'Inactive' },
];

export const CentralCoursesCatalogPage: React.FC = () => {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const initialUnivParam = searchParams.get('universityId');
  const parsedUniv = initialUnivParam ? Number(initialUnivParam) : undefined;

  const [universityId, setUniversityId] = useState<number | undefined>(
    parsedUniv && Number.isInteger(parsedUniv) && parsedUniv > 0 ? parsedUniv : undefined
  );
  const [search, setSearch] = useState('');
  const [degreeType, setDegreeType] = useState<'' | CourseDegreeType>('');
  const [scopeFilter, setScopeFilter] = useState<'' | CentralCourseOfferingScope>('');
  const [statusFilter, setStatusFilter] = useState<'' | AcademicRecordStatus>('');
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(10);

  const [isModalOpen, setIsModalOpen] = useState(false);
  const [editingCourse, setEditingCourse] = useState<CentralCourseResponse | null>(null);
  const [statusTarget, setStatusTarget] = useState<CentralCourseResponse | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<CentralCourseResponse | null>(null);
  const [feedback, setFeedback] = useState<{ type: 'success' | 'error'; message: string } | null>(
    null
  );

  const { data: universitiesPage } = useUniversities({ page: 0, size: 100 });
  const universities = universitiesPage?.content ?? [];
  const universityMap = useMemo(() => {
    const m = new Map<number, string>();
    universities.forEach((u) => m.set(u.id, u.name));
    return m;
  }, [universities]);

  const {
    data: coursesPage,
    isLoading,
    isError,
    error,
    refetch,
  } = useCentralCourses({
    universityId,
    status: statusFilter || undefined,
    degreeType: degreeType || undefined,
    search: search.trim() || undefined,
    page,
    size: pageSize,
  });

  const { data: allCountPage } = useCentralCourses({ universityId, page: 0, size: 1 });
  const { data: activeCountPage } = useCentralCourses({
    universityId,
    status: 'ACTIVE',
    page: 0,
    size: 1,
  });
  const { data: inactiveCountPage } = useCentralCourses({
    universityId,
    status: 'INACTIVE',
    page: 0,
    size: 1,
  });

  const createCourse = useCreateCentralCourse();
  const updateCourse = useUpdateCentralCourse();
  const updateCourseStatus = useUpdateCentralCourseStatus();
  const deleteCourse = useDeleteCentralCourse();

  const filteredRows = useMemo(() => {
    const content = coursesPage?.content ?? [];
    if (!scopeFilter) return content;
    return content.filter((c) => c.offeringScope === scopeFilter);
  }, [coursesPage?.content, scopeFilter]);

  const totalCount = allCountPage?.totalElements ?? 0;
  const activeCount = activeCountPage?.totalElements ?? 0;
  const inactiveCount = inactiveCountPage?.totalElements ?? 0;

  const handleUniversityChange = (raw: string) => {
    const next = raw ? Number(raw) : undefined;
    setUniversityId(next);
    setPage(0);
    if (next) {
      setSearchParams({ universityId: String(next) });
    } else {
      setSearchParams({});
    }
  };

  const handleSubmitModal = async (values: CentralCourseFormValues) => {
    setFeedback(null);
    if (editingCourse) {
      await updateCourse.mutateAsync({
        id: editingCourse.id,
        payload: {
          name: values.name.trim(),
          variantName: values.variantName?.trim() || null,
          offeringScope: values.offeringScope,
          durationSemesters: values.durationSemesters,
          expectedVersion: editingCourse.version,
        },
      });
      setFeedback({ type: 'success', message: `Updated central course "${values.name.trim()}".` });
    } else {
      await createCourse.mutateAsync({
        universityId:
          values.universityId != null && values.universityId !== ''
            ? Number(values.universityId)
            : null,
        code: values.code.trim().toUpperCase(),
        name: values.name.trim(),
        degreeType: values.degreeType,
        courseFamily: values.courseFamily.trim().toUpperCase(),
        variantName: values.variantName?.trim() || null,
        offeringScope: values.offeringScope,
        durationSemesters: values.durationSemesters,
      });
      setFeedback({ type: 'success', message: `Created central course "${values.name.trim()}".` });
    }
  };

  const handleConfirmStatus = async () => {
    if (!statusTarget) return;
    const nextStatus = statusTarget.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
    try {
      await updateCourseStatus.mutateAsync({
        id: statusTarget.id,
        payload: { status: nextStatus, expectedVersion: statusTarget.version },
      });
      setStatusTarget(null);
      setFeedback({
        type: 'success',
        message: `Course ${statusTarget.code} is now ${RECORD_STATUS_LABELS[nextStatus]}.`,
      });
    } catch (err) {
      setStatusTarget(null);
      setFeedback({ type: 'error', message: getCentralAcademicErrorMessage(err) });
    }
  };

  const handleConfirmDelete = async () => {
    if (!deleteTarget) return;
    try {
      await deleteCourse.mutateAsync({
        id: deleteTarget.id,
        expectedVersion: deleteTarget.version,
      });
      setDeleteTarget(null);
      setFeedback({ type: 'success', message: `Deleted central course "${deleteTarget.code}".` });
    } catch (err) {
      setDeleteTarget(null);
      setFeedback({ type: 'error', message: getCentralAcademicErrorMessage(err) });
    }
  };

  const handleReset = () => {
    handleUniversityChange('');
    setSearch('');
    setDegreeType('');
    setScopeFilter('');
    setStatusFilter('');
    setPage(0);
  };

  return (
    <PageContainer maxWidth="7xl">
      <div className="space-y-6">
        {/* Breadcrumb & Header */}
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div className="space-y-1.5">
            <nav
              aria-label="Breadcrumb"
              className="flex items-center gap-1.5 text-xs text-content-secondary"
            >
              <Link
                to="/admin/dashboard"
                className="inline-flex items-center gap-1 hover:text-content-primary transition-colors"
              >
                <Home className="h-3.5 w-3.5" />
                <span>Central Academic</span>
              </Link>
              <ChevronRight className="h-3.5 w-3.5" />
              <span className="font-semibold text-primary">Central Courses</span>
            </nav>
            <div className="flex items-center gap-3">
              <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-primary/10 text-primary">
                <Layers className="h-5 w-5" />
              </div>
              <div>
                <h1 className="text-2xl font-bold tracking-tight text-content-primary">
                  Central Courses Catalog
                </h1>
                <p className="text-sm text-content-secondary">
                  Manage global central courses, variants, offering scopes, and curriculum templates.
                </p>
              </div>
            </div>
          </div>

          <Button
            onClick={() => {
              setEditingCourse(null);
              setIsModalOpen(true);
            }}
          >
            <Plus className="mr-1.5 h-4 w-4" />
            Add Course
          </Button>
        </div>

        {feedback && (
          <Alert variant={feedback.type} onClose={() => setFeedback(null)}>
            {feedback.message}
          </Alert>
        )}

        {/* KPI Cards */}
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <KpiCard label="Total Courses" value={totalCount} icon={Layers} tone="primary" />
          <KpiCard label="Active Courses" value={activeCount} icon={CheckCircle2} tone="success" />
          <KpiCard label="Inactive Courses" value={inactiveCount} icon={PauseCircle} tone="warning" />
          <KpiCard
            label="Universities"
            value={universitiesPage?.totalElements ?? 0}
            icon={GraduationCap}
            tone="info"
          />
        </div>

        <Card className="overflow-hidden">
          <div className="border-b border-line px-4 pt-3 flex flex-wrap items-center gap-4">
            {STATUS_TABS.map((tab) => {
              const isActive = statusFilter === tab.key;
              const count =
                tab.key === ''
                  ? totalCount
                  : tab.key === 'ACTIVE'
                    ? activeCount
                    : inactiveCount;
              return (
                <button
                  key={tab.label}
                  type="button"
                  onClick={() => {
                    setStatusFilter(tab.key);
                    setPage(0);
                  }}
                  className={clsx(
                    'pb-3 text-sm font-medium border-b-2 transition-colors',
                    isActive
                      ? 'border-primary text-primary'
                      : 'border-transparent text-content-secondary hover:text-content-primary'
                  )}
                >
                  {tab.label} ({count})
                </button>
              );
            })}
          </div>

          {/* Filter Bar */}
          <div className="p-4 border-b border-line bg-subtle/40 grid grid-cols-1 gap-3 md:grid-cols-12">
            <div className="md:col-span-4 relative">
              <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-content-secondary" />
              <Input
                aria-label="Search central courses"
                placeholder="Search by course name, code, family, or variant..."
                value={search}
                onChange={(e) => {
                  setSearch(e.target.value);
                  setPage(0);
                }}
                className="pl-9"
              />
            </div>
            <div className="md:col-span-3">
              <Select
                aria-label="Filter by university"
                value={universityId ? String(universityId) : ''}
                options={[
                  { value: '', label: 'All Universities' },
                  ...universities.map((u) => ({
                    value: String(u.id),
                    label: `${u.shortName || u.code} — ${u.name}`,
                  })),
                ]}
                onChange={(e) => handleUniversityChange(e.target.value)}
              />
            </div>
            <div className="md:col-span-2">
              <Select
                aria-label="Filter by degree level"
                value={degreeType}
                options={[
                  { value: '', label: 'All Levels' },
                  ...(Object.keys(DEGREE_TYPE_LABELS) as CourseDegreeType[]).map((v) => ({
                    value: v,
                    label: DEGREE_TYPE_LABELS[v],
                  })),
                ]}
                onChange={(e) => {
                  setDegreeType(e.target.value as '' | CourseDegreeType);
                  setPage(0);
                }}
              />
            </div>
            <div className="md:col-span-2">
              <Select
                aria-label="Filter by offering scope"
                value={scopeFilter}
                options={[
                  { value: '', label: 'All Scopes' },
                  ...(Object.keys(OFFERING_SCOPE_LABELS) as CentralCourseOfferingScope[]).map(
                    (v) => ({
                      value: v,
                      label: OFFERING_SCOPE_LABELS[v],
                    })
                  ),
                ]}
                onChange={(e) =>
                  setScopeFilter(e.target.value as '' | CentralCourseOfferingScope)
                }
              />
            </div>
            <div className="md:col-span-1 flex justify-end">
              <Button variant="outline" onClick={handleReset} title="Reset filters" className="w-full">
                <RotateCcw className="h-3.5 w-3.5" />
              </Button>
            </div>
          </div>

          {isLoading ? (
            <div className="py-16 flex flex-col items-center justify-center">
              <LoadingSpinner size="lg" />
              <p className="mt-3 text-sm text-content-secondary">Loading central courses...</p>
            </div>
          ) : isError ? (
            <div className="p-6">
              <ErrorState
                title="Failed to load central courses"
                message={getCentralAcademicErrorMessage(error)}
                onRetry={() => refetch()}
              />
            </div>
          ) : filteredRows.length === 0 ? (
            <div className="p-8">
              <EmptyState
                title="No central courses found"
                description={
                  universities.length === 0
                    ? 'Create at least one university before adding central courses.'
                    : 'No central courses match your current filters.'
                }
                action={
                  universities.length > 0 ? (
                    <Button
                      onClick={() => {
                        setEditingCourse(null);
                        setIsModalOpen(true);
                      }}
                    >
                      <Plus className="mr-1.5 h-4 w-4" />
                      Add Course
                    </Button>
                  ) : (
                    <Button variant="outline" onClick={() => navigate('/admin/universities')}>
                      Go to Universities
                    </Button>
                  )
                }
              />
            </div>
          ) : (
            <>
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead className="border-b border-line bg-subtle/60 text-xs font-semibold uppercase tracking-wide text-content-secondary">
                    <tr>
                      <th className="px-4 py-3 w-12">#</th>
                      <th className="px-4 py-3">Course Code</th>
                      <th className="px-4 py-3">Course Name</th>
                      <th className="px-4 py-3">Level</th>
                      <th className="px-4 py-3">Offering Scope</th>
                      <th className="px-4 py-3">University</th>
                      <th className="px-4 py-3">Readiness</th>
                      <th className="px-4 py-3">Status</th>
                      <th className="px-4 py-3 text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-line">
                    {filteredRows.map((c, idx) => (
                      <tr key={c.id} className="hover:bg-subtle/40 transition-colors">
                        <td className="px-4 py-3 text-xs text-content-secondary">
                          {page * pageSize + idx + 1}
                        </td>
                        <td className="px-4 py-3">
                          <span className="inline-flex rounded-md bg-primary/10 px-2 py-0.5 font-mono text-xs font-semibold text-primary">
                            {c.code}
                          </span>
                        </td>
                        <td className="px-4 py-3">
                          <div className="font-semibold text-content-primary">{c.name}</div>
                          <div className="text-xs text-content-secondary">
                            Family: {c.courseFamily}
                            {c.variantName ? ` · ${c.variantName}` : ''} ·{' '}
                            {formatSemestersDuration(c.durationSemesters)}
                          </div>
                        </td>
                        <td className="px-4 py-3 text-xs font-medium">{c.degreeType}</td>
                        <td className="px-4 py-3 text-xs text-content-secondary">
                          {OFFERING_SCOPE_LABELS[c.offeringScope]}
                        </td>
                        <td className="px-4 py-3 text-xs font-medium text-content-primary">
                          {c.universityId != null ? (
                            universityMap.get(c.universityId) ?? `University #${c.universityId}`
                          ) : (
                            <div>
                              <span>Global</span>
                              {c.universityMapped && c.mappedUniversityName && (
                                <div className="text-[11px] font-normal text-content-secondary">
                                  Associated: {c.mappedUniversityName}
                                </div>
                              )}
                            </div>
                          )}
                        </td>
                        <td className="px-4 py-3">
                          <StatusBadge
                            variant={c.curriculumReady ? 'success' : 'neutral'}
                            label={c.curriculumReady ? 'Template Ready' : 'Draft / Pending'}
                          />
                        </td>
                        <td className="px-4 py-3">
                          <StatusBadge
                            variant={c.status === 'ACTIVE' ? 'success' : 'warning'}
                            label={RECORD_STATUS_LABELS[c.status]}
                          />
                        </td>
                        <td className="px-4 py-3 text-right">
                          <div className="inline-flex items-center gap-1.5">
                            <Button
                              size="sm"
                              variant="outline"
                              title="View details & curriculum versions"
                              onClick={() => navigate(`/admin/central-catalog/courses/${c.id}`)}
                            >
                              <Eye className="h-3.5 w-3.5" />
                            </Button>
                            <Button
                              size="sm"
                              variant="outline"
                              title="Edit course"
                              onClick={() => {
                                setEditingCourse(c);
                                setIsModalOpen(true);
                              }}
                            >
                              <Edit2 className="h-3.5 w-3.5" />
                            </Button>
                            <Button
                              size="sm"
                              variant="outline"
                              title={c.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}
                              onClick={() => setStatusTarget(c)}
                            >
                              <Power className="h-3.5 w-3.5" />
                            </Button>
                            <Button
                              size="sm"
                              variant="outline"
                              title="Delete unused course"
                              onClick={() => setDeleteTarget(c)}
                            >
                              <Trash2 className="h-3.5 w-3.5 text-rose-600" />
                            </Button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              <div className="flex flex-col gap-3 border-t border-line px-4 py-3 sm:flex-row sm:items-center sm:justify-between">
                <div className="text-xs text-content-secondary">
                  Showing {filteredRows.length} of {coursesPage?.totalElements ?? 0} central courses
                </div>
                <div className="flex items-center gap-2">
                  <Select
                    aria-label="Rows per page"
                    value={String(pageSize)}
                    options={[
                      { value: '10', label: '10 / page' },
                      { value: '20', label: '20 / page' },
                      { value: '50', label: '50 / page' },
                    ]}
                    onChange={(e) => {
                      setPageSize(Number(e.target.value));
                      setPage(0);
                    }}
                  />
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={!coursesPage || page === 0}
                    onClick={() => setPage((p) => Math.max(0, p - 1))}
                  >
                    Previous
                  </Button>
                  <span className="text-xs font-medium text-content-primary px-2">
                    Page {page + 1} of {Math.max(1, coursesPage?.totalPages ?? 1)}
                  </span>
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={!coursesPage || page + 1 >= (coursesPage.totalPages || 1)}
                    onClick={() => setPage((p) => p + 1)}
                  >
                    Next
                  </Button>
                </div>
              </div>
            </>
          )}
        </Card>
      </div>

      <CentralCourseFormModal
        isOpen={isModalOpen}
        onClose={() => setIsModalOpen(false)}
        universities={universities}
        defaultUniversityId={universityId}
        initialCourse={editingCourse}
        onSubmit={handleSubmitModal}
        isSubmitting={createCourse.isPending || updateCourse.isPending}
      />

      <CentralConfirmModal
        isOpen={Boolean(statusTarget)}
        onClose={() => setStatusTarget(null)}
        onConfirm={handleConfirmStatus}
        title={
          statusTarget?.status === 'ACTIVE'
            ? `Deactivate ${statusTarget.code}?`
            : `Activate ${statusTarget?.code}?`
        }
        message={
          statusTarget?.status === 'ACTIVE'
            ? 'Deactivating this central course prevents colleges from adopting it.'
            : 'Activating this central course makes it eligible for college adoption when a verified published template exists.'
        }
        confirmLabel={statusTarget?.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}
        confirmVariant={statusTarget?.status === 'ACTIVE' ? 'danger' : 'primary'}
        isLoading={updateCourseStatus.isPending}
      />

      <CentralConfirmModal
        isOpen={Boolean(deleteTarget)}
        onClose={() => setDeleteTarget(null)}
        onConfirm={handleConfirmDelete}
        title={`Delete Central Course ${deleteTarget?.code}?`}
        message="Only unused central courses without curriculum templates or college adoptions can be deleted."
        confirmLabel="Delete Course"
        confirmVariant="danger"
        isLoading={deleteCourse.isPending}
      />
    </PageContainer>
  );
};
