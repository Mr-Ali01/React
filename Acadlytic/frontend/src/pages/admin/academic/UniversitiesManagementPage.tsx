import React, { useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  CheckCircle2,
  ChevronRight,
  Edit2,
  GraduationCap,
  Home,
  MapPin,
  PauseCircle,
  Plus,
  RotateCcw,
  Search,
  Settings2,
} from 'lucide-react';
import { clsx } from 'clsx';
import { PageContainer } from '@/components/layout/PageContainer';
import { EmptyState, KpiCard, StatusBadge } from '@/components/dashboard';
import { Alert, Button, Card, ErrorState, Input, LoadingSpinner, Select } from '@/components/ui';
import {
  UniversityFormModal,
  type UniversityFormValues,
} from '@/components/central-academic/UniversityFormModal';
import {
  getCentralAcademicErrorMessage,
  RECORD_STATUS_LABELS,
  UNIVERSITY_TYPE_LABELS,
} from '@/components/central-academic/centralAcademicLabels';
import {
  useCreateUniversity,
  useUniversities,
  useUpdateUniversity,
} from '@/hooks/useCentralAcademic';
import type { AcademicRecordStatus } from '@/types/academic';
import type { UniversityResponse, UniversityType } from '@/types/centralAcademic';

const STATUS_TABS: Array<{ key: '' | AcademicRecordStatus; label: string }> = [
  { key: '', label: 'All Universities' },
  { key: 'ACTIVE', label: 'Active' },
  { key: 'INACTIVE', label: 'Inactive' },
];

const UNIVERSITY_TYPE_FILTER_OPTIONS = [
  { value: '', label: 'All Types' },
  ...(Object.keys(UNIVERSITY_TYPE_LABELS) as UniversityType[]).map((value) => ({
    value,
    label: UNIVERSITY_TYPE_LABELS[value],
  })),
];

const STATUS_FILTER_OPTIONS = [
  { value: '', label: 'All Statuses' },
  { value: 'ACTIVE', label: 'Active' },
  { value: 'INACTIVE', label: 'Inactive' },
];

export const UniversitiesManagementPage: React.FC = () => {
  const navigate = useNavigate();
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<'' | AcademicRecordStatus>('');
  const [typeFilter, setTypeFilter] = useState<'' | UniversityType>('');
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(10);

  const [isModalOpen, setIsModalOpen] = useState(false);
  const [editingUniversity, setEditingUniversity] = useState<UniversityResponse | null>(null);
  const [feedback, setFeedback] = useState<{ type: 'success' | 'error'; message: string } | null>(
    null
  );

  const {
    data: universitiesPage,
    isLoading,
    isError,
    error,
    refetch,
  } = useUniversities({
    search: search.trim() || undefined,
    status: statusFilter || undefined,
    page,
    size: pageSize,
  });

  // Authoritative counts across statuses
  const { data: allCountPage } = useUniversities({ page: 0, size: 1 });
  const { data: activeCountPage } = useUniversities({ status: 'ACTIVE', page: 0, size: 1 });
  const { data: inactiveCountPage } = useUniversities({ status: 'INACTIVE', page: 0, size: 1 });

  const createUniversity = useCreateUniversity();
  const updateUniversity = useUpdateUniversity();

  const filteredRows = useMemo(() => {
    const content = universitiesPage?.content ?? [];
    if (!typeFilter) return content;
    return content.filter((u) => u.universityType === typeFilter);
  }, [universitiesPage?.content, typeFilter]);

  const totalCount = allCountPage?.totalElements ?? 0;
  const activeCount = activeCountPage?.totalElements ?? 0;
  const inactiveCount = inactiveCountPage?.totalElements ?? 0;

  const handleOpenCreate = () => {
    setEditingUniversity(null);
    setIsModalOpen(true);
  };

  const handleOpenEdit = (university: UniversityResponse) => {
    setEditingUniversity(university);
    setIsModalOpen(true);
  };

  const handleSubmitModal = async (values: UniversityFormValues) => {
    setFeedback(null);
    if (editingUniversity) {
      await updateUniversity.mutateAsync({
        id: editingUniversity.id,
        payload: {
          name: values.name.trim(),
          shortName: values.shortName?.trim() || null,
          location: values.location?.trim() || null,
          universityType: values.universityType,
          expectedVersion: editingUniversity.version,
        },
      });
      setFeedback({ type: 'success', message: `Updated university "${values.name.trim()}".` });
    } else {
      await createUniversity.mutateAsync({
        code: values.code.trim().toUpperCase(),
        name: values.name.trim(),
        shortName: values.shortName?.trim() || null,
        location: values.location?.trim() || null,
        universityType: values.universityType,
      });
      setFeedback({ type: 'success', message: `Created university "${values.name.trim()}".` });
    }
  };

  const handleResetFilters = () => {
    setSearch('');
    setStatusFilter('');
    setTypeFilter('');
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
              <span className="font-semibold text-primary">Universities</span>
            </nav>
            <div className="flex items-center gap-3">
              <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-primary/10 text-primary">
                <GraduationCap className="h-5 w-5" />
              </div>
              <div>
                <h1 className="text-2xl font-bold tracking-tight text-content-primary">
                  Universities
                </h1>
                <p className="text-sm text-content-secondary">
                  Manage University master data for course standardization and college affiliation.
                </p>
              </div>
            </div>
          </div>

          <Button onClick={handleOpenCreate} className="shrink-0">
            <Plus className="mr-1.5 h-4 w-4" />
            Add University
          </Button>
        </div>

        {feedback && (
          <Alert variant={feedback.type} onClose={() => setFeedback(null)}>
            {feedback.message}
          </Alert>
        )}

        {/* Authoritative KPI Cards */}
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
          <KpiCard
            label="Total Universities"
            value={totalCount}
            icon={GraduationCap}
            tone="primary"
          />
          <KpiCard
            label="Active Universities"
            value={activeCount}
            icon={CheckCircle2}
            tone="success"
          />
          <KpiCard
            label="Inactive Universities"
            value={inactiveCount}
            icon={PauseCircle}
            tone="warning"
          />
        </div>

        {/* Status Tabs + Filters + Table */}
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

          <div className="p-4 border-b border-line bg-subtle/40 grid grid-cols-1 gap-3 md:grid-cols-12">
            <div className="md:col-span-6 relative">
              <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-content-secondary" />
              <Input
                aria-label="Search universities"
                placeholder="Search by university name, short name, or code..."
                value={search}
                onChange={(e) => {
                  setSearch(e.target.value);
                  setPage(0);
                }}
                className="pl-9"
              />
            </div>
            <div className="md:col-span-2">
              <Select
                aria-label="Filter by university type"
                value={typeFilter}
                options={UNIVERSITY_TYPE_FILTER_OPTIONS}
                onChange={(e) => setTypeFilter(e.target.value as '' | UniversityType)}
              />
            </div>
            <div className="md:col-span-2">
              <Select
                aria-label="Filter by status"
                value={statusFilter}
                options={STATUS_FILTER_OPTIONS}
                onChange={(e) => {
                  setStatusFilter(e.target.value as '' | AcademicRecordStatus);
                  setPage(0);
                }}
              />
            </div>
            <div className="md:col-span-2 flex justify-end">
              <Button variant="outline" onClick={handleResetFilters} className="w-full md:w-auto">
                <RotateCcw className="mr-1.5 h-3.5 w-3.5" />
                Reset
              </Button>
            </div>
          </div>

          {isLoading ? (
            <div className="py-16 flex flex-col items-center justify-center">
              <LoadingSpinner size="lg" />
              <p className="mt-3 text-sm text-content-secondary">Loading universities...</p>
            </div>
          ) : isError ? (
            <div className="p-6">
              <ErrorState
                title="Failed to load universities"
                message={getCentralAcademicErrorMessage(error)}
                onRetry={() => refetch()}
              />
            </div>
          ) : filteredRows.length === 0 ? (
            <div className="p-8">
              <EmptyState
                title="No universities found"
                description={
                  search || statusFilter || typeFilter
                    ? 'No universities match your current search or filter criteria.'
                    : 'No universities have been registered yet. Add a university to begin configuring the central catalog.'
                }
                action={
                  search || statusFilter || typeFilter ? (
                    <Button variant="outline" onClick={handleResetFilters}>
                      Reset Filters
                    </Button>
                  ) : (
                    <Button onClick={handleOpenCreate}>
                      <Plus className="mr-1.5 h-4 w-4" />
                      Add University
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
                      <th className="px-4 py-3">University</th>
                      <th className="px-4 py-3">Code</th>
                      <th className="px-4 py-3">Type</th>
                      <th className="px-4 py-3">Location</th>
                      <th className="px-4 py-3">Status</th>
                      <th className="px-4 py-3 text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-line">
                    {filteredRows.map((u, idx) => (
                      <tr key={u.id} className="hover:bg-subtle/40 transition-colors">
                        <td className="px-4 py-3 text-xs text-content-secondary">
                          {page * pageSize + idx + 1}
                        </td>
                        <td className="px-4 py-3">
                          <div className="font-semibold text-content-primary">{u.name}</div>
                          {u.shortName && (
                            <div className="text-xs text-content-secondary">{u.shortName}</div>
                          )}
                        </td>
                        <td className="px-4 py-3">
                          <span className="inline-flex items-center rounded-md bg-primary/10 px-2 py-0.5 font-mono text-xs font-semibold text-primary">
                            {u.code}
                          </span>
                        </td>
                        <td className="px-4 py-3 text-xs font-medium text-content-primary">
                          {UNIVERSITY_TYPE_LABELS[u.universityType]}
                        </td>
                        <td className="px-4 py-3 text-xs text-content-secondary">
                          {u.location ? (
                            <span className="inline-flex items-center gap-1">
                              <MapPin className="h-3.5 w-3.5 shrink-0" />
                              {u.location}
                            </span>
                          ) : (
                            <span className="italic">Not specified</span>
                          )}
                        </td>
                        <td className="px-4 py-3">
                          <StatusBadge
                            variant={u.status === 'ACTIVE' ? 'success' : 'warning'}
                            label={RECORD_STATUS_LABELS[u.status]}
                          />
                        </td>
                        <td className="px-4 py-3 text-right">
                          <div className="inline-flex items-center gap-2">
                            <Button
                              size="sm"
                              variant="outline"
                              onClick={() => handleOpenEdit(u)}
                              title="Edit university"
                            >
                              <Edit2 className="h-3.5 w-3.5" />
                            </Button>
                            <Button
                              size="sm"
                              variant="outline"
                              onClick={() => navigate(`/admin/universities/${u.id}`)}
                            >
                              <Settings2 className="mr-1.5 h-3.5 w-3.5" />
                              Manage
                            </Button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              {/* Pagination */}
              <div className="flex flex-col gap-3 border-t border-line px-4 py-3 sm:flex-row sm:items-center sm:justify-between">
                <div className="text-xs text-content-secondary">
                  Showing {filteredRows.length} of {universitiesPage?.totalElements ?? 0}{' '}
                  universities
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
                    disabled={!universitiesPage || page === 0}
                    onClick={() => setPage((p) => Math.max(0, p - 1))}
                  >
                    Previous
                  </Button>
                  <span className="text-xs font-medium text-content-primary px-2">
                    Page {page + 1} of {Math.max(1, universitiesPage?.totalPages ?? 1)}
                  </span>
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={
                      !universitiesPage || page + 1 >= (universitiesPage.totalPages || 1)
                    }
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

      <UniversityFormModal
        isOpen={isModalOpen}
        onClose={() => setIsModalOpen(false)}
        initialUniversity={editingUniversity}
        onSubmit={handleSubmitModal}
        isSubmitting={createUniversity.isPending || updateUniversity.isPending}
      />
    </PageContainer>
  );
};
