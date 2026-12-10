import React, { useMemo, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import {
  BookOpen,
  CheckCircle2,
  ChevronRight,
  Edit2,
  FlaskConical,
  GraduationCap,
  Home,
  PauseCircle,
  Plus,
  Power,
  RotateCcw,
  Search,
} from 'lucide-react';
import { clsx } from 'clsx';
import { PageContainer } from '@/components/layout/PageContainer';
import { EmptyState, KpiCard, StatusBadge } from '@/components/dashboard';
import { Alert, Button, Card, ErrorState, Input, LoadingSpinner, Select } from '@/components/ui';
import { CentralConfirmModal } from '@/components/central-academic/CentralConfirmModal';
import {
  CentralSubjectFormModal,
  type CentralSubjectFormValues,
} from '@/components/central-academic/CentralSubjectFormModal';
import {
  getCentralAcademicErrorMessage,
  RECORD_STATUS_LABELS,
  UNIT_TYPE_LABELS,
} from '@/components/central-academic/centralAcademicLabels';
import {
  useCentralSubjects,
  useCreateCentralSubject,
  useUniversities,
  useUpdateCentralSubject,
  useUpdateCentralSubjectStatus,
} from '@/hooks/useCentralAcademic';
import type { AcademicRecordStatus, AcademicUnitType } from '@/types/academic';
import type { CentralSubjectResponse } from '@/types/centralAcademic';

const UNIT_TABS: Array<{ key: '' | AcademicUnitType; label: string }> = [
  { key: '', label: 'All Units' },
  { key: 'THEORY', label: 'Theory' },
  { key: 'LAB', label: 'Lab' },
  { key: 'PRACTICAL', label: 'Practical' },
  { key: 'PROJECT', label: 'Project' },
  { key: 'SEMINAR', label: 'Seminar' },
];

export const CentralSubjectsCatalogPage: React.FC = () => {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const initialUnivParam = searchParams.get('universityId');
  const parsedUniv = initialUnivParam ? Number(initialUnivParam) : undefined;

  const [universityId, setUniversityId] = useState<number | undefined>(
    parsedUniv && Number.isInteger(parsedUniv) && parsedUniv > 0 ? parsedUniv : undefined
  );
  const [search, setSearch] = useState('');
  const [unitTypeFilter, setUnitTypeFilter] = useState<'' | AcademicUnitType>('');
  const [statusFilter, setStatusFilter] = useState<'' | AcademicRecordStatus>('');
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(10);

  const [isModalOpen, setIsModalOpen] = useState(false);
  const [modalDefaultUnit, setModalDefaultUnit] = useState<AcademicUnitType>('THEORY');
  const [editingSubject, setEditingSubject] = useState<CentralSubjectResponse | null>(null);
  const [statusTarget, setStatusTarget] = useState<CentralSubjectResponse | null>(null);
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
    data: subjectsPage,
    isLoading,
    isError,
    error,
    refetch,
  } = useCentralSubjects({
    universityId,
    status: statusFilter || undefined,
    search: search.trim() || undefined,
    page,
    size: pageSize,
  });

  const { data: allCountPage } = useCentralSubjects({ universityId, page: 0, size: 1 });
  const { data: activeCountPage } = useCentralSubjects({
    universityId,
    status: 'ACTIVE',
    page: 0,
    size: 1,
  });
  const { data: inactiveCountPage } = useCentralSubjects({
    universityId,
    status: 'INACTIVE',
    page: 0,
    size: 1,
  });

  const createSubject = useCreateCentralSubject();
  const updateSubject = useUpdateCentralSubject();
  const updateSubjectStatus = useUpdateCentralSubjectStatus();

  const filteredRows = useMemo(() => {
    const content = subjectsPage?.content ?? [];
    if (!unitTypeFilter) return content;
    return content.filter((s) => s.defaultUnitType === unitTypeFilter);
  }, [subjectsPage?.content, unitTypeFilter]);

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

  const handleOpenCreate = (unitType: AcademicUnitType) => {
    setEditingSubject(null);
    setModalDefaultUnit(unitType);
    setIsModalOpen(true);
  };

  const handleSubmitModal = async (values: CentralSubjectFormValues) => {
    setFeedback(null);
    if (editingSubject) {
      await updateSubject.mutateAsync({
        id: editingSubject.id,
        payload: {
          officialName: values.officialName.trim(),
          defaultUnitType: values.defaultUnitType,
          expectedVersion: editingSubject.version,
        },
      });
      setFeedback({
        type: 'success',
        message: `Updated central subject "${values.officialCode.trim().toUpperCase()}".`,
      });
    } else {
      await createSubject.mutateAsync({
        universityId:
          values.universityId != null && values.universityId !== ''
            ? Number(values.universityId)
            : null,
        officialCode: values.officialCode.trim().toUpperCase(),
        officialName: values.officialName.trim(),
        contextKey: values.contextKey.trim().toUpperCase(),
        defaultUnitType: values.defaultUnitType,
      });
      setFeedback({
        type: 'success',
        message: `Created central subject "${values.officialCode.trim().toUpperCase()}".`,
      });
    }
  };

  const handleConfirmStatus = async () => {
    if (!statusTarget) return;
    const nextStatus = statusTarget.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
    try {
      await updateSubjectStatus.mutateAsync({
        id: statusTarget.id,
        payload: { status: nextStatus, expectedVersion: statusTarget.version },
      });
      setStatusTarget(null);
      setFeedback({
        type: 'success',
        message: `Subject ${statusTarget.officialCode} is now ${RECORD_STATUS_LABELS[nextStatus]}.`,
      });
    } catch (err) {
      setStatusTarget(null);
      setFeedback({ type: 'error', message: getCentralAcademicErrorMessage(err) });
    }
  };

  const handleReset = () => {
    handleUniversityChange('');
    setSearch('');
    setUnitTypeFilter('');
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
              <span className="font-semibold text-primary">Central Subjects</span>
            </nav>
            <div className="flex items-center gap-3">
              <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-primary/10 text-primary">
                <BookOpen className="h-5 w-5" />
              </div>
              <div>
                <h1 className="text-2xl font-bold tracking-tight text-content-primary">
                  Central Subjects &amp; Labs
                </h1>
                <p className="text-sm text-content-secondary">
                  Manage university-scoped reusable subjects and labs. Credits and marks are set per
                  curriculum assignment.
                </p>
              </div>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <Button variant="outline" onClick={() => handleOpenCreate('LAB')}>
              <FlaskConical className="mr-1.5 h-4 w-4" />
              Add Lab
            </Button>
            <Button onClick={() => handleOpenCreate('THEORY')}>
              <Plus className="mr-1.5 h-4 w-4" />
              Add Subject
            </Button>
          </div>
        </div>

        {feedback && (
          <Alert variant={feedback.type} onClose={() => setFeedback(null)}>
            {feedback.message}
          </Alert>
        )}

        {/* KPI Cards */}
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <KpiCard
            label="Total Subjects"
            value={allCountPage?.totalElements ?? 0}
            icon={BookOpen}
            tone="primary"
          />
          <KpiCard
            label="Active Subjects"
            value={activeCountPage?.totalElements ?? 0}
            icon={CheckCircle2}
            tone="success"
          />
          <KpiCard
            label="Inactive Subjects"
            value={inactiveCountPage?.totalElements ?? 0}
            icon={PauseCircle}
            tone="warning"
          />
          <KpiCard
            label="Universities"
            value={universitiesPage?.totalElements ?? 0}
            icon={GraduationCap}
            tone="info"
          />
        </div>

        <Card className="overflow-hidden">
          <div className="border-b border-line px-4 pt-3 flex flex-wrap items-center gap-4">
            {UNIT_TABS.map((tab) => {
              const isActive = unitTypeFilter === tab.key;
              return (
                <button
                  key={tab.label}
                  type="button"
                  onClick={() => setUnitTypeFilter(tab.key)}
                  className={clsx(
                    'pb-3 text-sm font-medium border-b-2 transition-colors',
                    isActive
                      ? 'border-primary text-primary'
                      : 'border-transparent text-content-secondary hover:text-content-primary'
                  )}
                >
                  {tab.label}
                </button>
              );
            })}
          </div>

          <div className="p-4 border-b border-line bg-subtle/40 grid grid-cols-1 gap-3 md:grid-cols-12">
            <div className="md:col-span-5 relative">
              <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-content-secondary" />
              <Input
                aria-label="Search central subjects"
                placeholder="Search by official subject code or name..."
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
                aria-label="Filter by status"
                value={statusFilter}
                options={[
                  { value: '', label: 'All Statuses' },
                  { value: 'ACTIVE', label: 'Active' },
                  { value: 'INACTIVE', label: 'Inactive' },
                ]}
                onChange={(e) => {
                  setStatusFilter(e.target.value as '' | AcademicRecordStatus);
                  setPage(0);
                }}
              />
            </div>
            <div className="md:col-span-2 flex justify-end">
              <Button variant="outline" onClick={handleReset} className="w-full md:w-auto">
                <RotateCcw className="mr-1.5 h-3.5 w-3.5" />
                Reset
              </Button>
            </div>
          </div>

          {isLoading ? (
            <div className="py-16 flex flex-col items-center justify-center">
              <LoadingSpinner size="lg" />
              <p className="mt-3 text-sm text-content-secondary">Loading central subjects...</p>
            </div>
          ) : isError ? (
            <div className="p-6">
              <ErrorState
                title="Failed to load central subjects"
                message={getCentralAcademicErrorMessage(error)}
                onRetry={() => refetch()}
              />
            </div>
          ) : filteredRows.length === 0 ? (
            <div className="p-8">
              <EmptyState
                title="No central subjects found"
                description={
                  universities.length === 0
                    ? 'Create a university before adding central subjects.'
                    : 'No central subjects match your current criteria.'
                }
                action={
                  universities.length > 0 ? (
                    <Button onClick={() => handleOpenCreate('THEORY')}>
                      <Plus className="mr-1.5 h-4 w-4" />
                      Add Subject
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
                      <th className="px-4 py-3">Official Code</th>
                      <th className="px-4 py-3">Official Name</th>
                      <th className="px-4 py-3">Context Key</th>
                      <th className="px-4 py-3">University</th>
                      <th className="px-4 py-3">Type</th>
                      <th className="px-4 py-3">Status</th>
                      <th className="px-4 py-3 text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-line">
                    {filteredRows.map((s, idx) => (
                      <tr key={s.id} className="hover:bg-subtle/40 transition-colors">
                        <td className="px-4 py-3 text-xs text-content-secondary">
                          {page * pageSize + idx + 1}
                        </td>
                        <td className="px-4 py-3">
                          <span className="inline-flex rounded-md bg-primary/10 px-2 py-0.5 font-mono text-xs font-semibold text-primary">
                            {s.officialCode}
                          </span>
                        </td>
                        <td className="px-4 py-3 font-semibold text-content-primary">
                          {s.officialName}
                        </td>
                        <td className="px-4 py-3 font-mono text-xs text-content-secondary">
                          {s.contextKey}
                        </td>
                        <td className="px-4 py-3 text-xs text-content-primary">
                          {s.universityId != null
                            ? (universityMap.get(s.universityId) ?? `University #${s.universityId}`)
                            : 'Global'}
                        </td>
                        <td className="px-4 py-3 text-xs font-medium">
                          {UNIT_TYPE_LABELS[s.defaultUnitType]}
                        </td>
                        <td className="px-4 py-3">
                          <StatusBadge
                            variant={s.status === 'ACTIVE' ? 'success' : 'warning'}
                            label={RECORD_STATUS_LABELS[s.status]}
                          />
                        </td>
                        <td className="px-4 py-3 text-right">
                          <div className="inline-flex items-center gap-1.5">
                            <Button
                              size="sm"
                              variant="outline"
                              title="Edit central subject"
                              onClick={() => {
                                setEditingSubject(s);
                                setIsModalOpen(true);
                              }}
                            >
                              <Edit2 className="h-3.5 w-3.5" />
                            </Button>
                            <Button
                              size="sm"
                              variant="outline"
                              title={s.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}
                              onClick={() => setStatusTarget(s)}
                            >
                              <Power className="h-3.5 w-3.5" />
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
                  Showing {filteredRows.length} of {subjectsPage?.totalElements ?? 0} central
                  subjects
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
                    disabled={!subjectsPage || page === 0}
                    onClick={() => setPage((p) => Math.max(0, p - 1))}
                  >
                    Previous
                  </Button>
                  <span className="text-xs font-medium text-content-primary px-2">
                    Page {page + 1} of {Math.max(1, subjectsPage?.totalPages ?? 1)}
                  </span>
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={!subjectsPage || page + 1 >= (subjectsPage.totalPages || 1)}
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

      <CentralSubjectFormModal
        isOpen={isModalOpen}
        onClose={() => setIsModalOpen(false)}
        universities={universities}
        defaultUniversityId={universityId}
        defaultUnitType={modalDefaultUnit}
        initialSubject={editingSubject}
        onSubmit={handleSubmitModal}
        isSubmitting={createSubject.isPending || updateSubject.isPending}
      />

      <CentralConfirmModal
        isOpen={Boolean(statusTarget)}
        onClose={() => setStatusTarget(null)}
        onConfirm={handleConfirmStatus}
        title={
          statusTarget?.status === 'ACTIVE'
            ? `Deactivate ${statusTarget.officialCode}?`
            : `Activate ${statusTarget?.officialCode}?`
        }
        message={
          statusTarget?.status === 'ACTIVE'
            ? 'Deactivating this central subject prevents new curriculum template assignments using it.'
            : 'Activating this central subject allows assigning it to draft central curricula.'
        }
        confirmLabel={statusTarget?.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}
        confirmVariant={statusTarget?.status === 'ACTIVE' ? 'danger' : 'primary'}
        isLoading={updateSubjectStatus.isPending}
      />
    </PageContainer>
  );
};
