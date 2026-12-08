import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ArrowRight, BookOpen, FlaskConical, GraduationCap, Plus, RotateCcw, Search } from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { EmptyState, KpiCard, StatusBadge } from '@/components/dashboard';
import { Alert, Button, Card, ErrorState, Input, LoadingSpinner, Select } from '@/components/ui';
import { AcademicConfirmModal } from '@/components/academic/AcademicConfirmModal';
import { SubjectCatalogFormModal } from '@/components/academic/SubjectCatalogFormModal';
import { isApiError } from '@/services/api';
import {
  getAcademicErrorMessage,
  useAcademicSummary,
  useCentralCatalogCourses,
  useSubjectCatalogMutations,
  useSubjectsCatalog,
} from '@/hooks/useAcademic';
import type {
  AcademicRecordStatus,
  AcademicUnitType,
  SubjectResponse,
} from '@/types/academic';

const UNIT_FILTER_OPTIONS = [
  { value: '', label: 'All Unit Types' },
  { value: 'THEORY', label: 'Theory' },
  { value: 'LAB', label: 'Lab' },
  { value: 'PRACTICAL', label: 'Practical' },
  { value: 'PROJECT', label: 'Project' },
  { value: 'SEMINAR', label: 'Seminar' },
];

const STATUS_FILTER_OPTIONS = [
  { value: '', label: 'All Statuses' },
  { value: 'ACTIVE', label: 'Active' },
  { value: 'INACTIVE', label: 'Inactive' },
];

export const SubjectsCatalogPage: React.FC = () => {
  const navigate = useNavigate();
  const [search, setSearch] = useState('');
  const [unitType, setUnitType] = useState<AcademicUnitType | ''>('');
  const [status, setStatus] = useState<AcademicRecordStatus | ''>('');
  const [page, setPage] = useState(0);
  const pageSize = 10;

  const { data: summary } = useAcademicSummary();
  const {
    data: centralCatalog,
    isError: isCatalogError,
    error: catalogError,
  } = useCentralCatalogCourses({});
  const {
    data: subjectsPage,
    isLoading,
    isError,
    error,
    refetch,
  } = useSubjectsCatalog({ search, unitType, status, page, size: pageSize });

  const isUnreconciled =
    summary?.manualSubjectCreationBlockedReason === 'COLLEGE_UNIVERSITY_NOT_RECONCILED' ||
    (isCatalogError &&
      isApiError(catalogError) &&
      (catalogError.errorCode === 'COLLEGE_UNIVERSITY_NOT_RECONCILED' ||
        catalogError.errorCode === 'AFFILIATION_RECONCILIATION_REQUIRED'));
  const hasAdoptedCentralCourse = (centralCatalog ?? []).some((entry) =>
    Boolean(entry.course.adopted)
  );
  const courseFirstBlocked =
    summary?.manualSubjectCreationAllowed !== undefined
      ? !summary.manualSubjectCreationAllowed
      : isUnreconciled || (centralCatalog !== undefined && !hasAdoptedCentralCourse);

  const { createSubject, updateSubject, updateSubjectStatus, deleteSubject } =
    useSubjectCatalogMutations();

  const [formOpen, setFormOpen] = useState(false);
  const [formInitialUnit, setFormInitialUnit] = useState<AcademicUnitType>('THEORY');
  const [editingSubject, setEditingSubject] = useState<SubjectResponse | null>(null);
  const [statusTarget, setStatusTarget] = useState<SubjectResponse | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<SubjectResponse | null>(null);
  const [bannerMsg, setBannerMsg] = useState<string | null>(null);

  const openCreate = (unit: AcademicUnitType) => {
    setEditingSubject(null);
    setFormInitialUnit(unit);
    setFormOpen(true);
  };

  const openEdit = (subject: SubjectResponse) => {
    setEditingSubject(subject);
    setFormInitialUnit(subject.defaultUnitType);
    setFormOpen(true);
  };

  const handleResetFilters = () => {
    setSearch('');
    setUnitType('');
    setStatus('');
    setPage(0);
  };

  const items = subjectsPage?.content ?? [];
  const totalPages = subjectsPage?.totalPages ?? 0;

  return (
    <PageContainer
      title="Subjects & Labs Catalog"
      subtitle="Create and manage the reusable academic catalog for your college."
      breadcrumbs={[
        { label: 'Academic Management', href: '/college/academic/courses' },
        { label: 'Subjects & Labs' },
      ]}
      actions={
        <div className="flex flex-wrap items-center gap-2">
          <Button
            type="button"
            disabled={courseFirstBlocked}
            onClick={() => openCreate('THEORY')}
          >
            <Plus className="h-4 w-4 mr-1.5" />
            Add Subject
          </Button>
          <Button
            type="button"
            variant="secondary"
            disabled={courseFirstBlocked}
            onClick={() => openCreate('LAB')}
          >
            <FlaskConical className="h-4 w-4 mr-1.5" />
            Add Lab
          </Button>
        </div>
      }
    >
      <div className="space-y-6">
        {courseFirstBlocked && (
          <Card>
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
              <div className="flex items-start gap-3">
                <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-primary/10 text-primary shrink-0">
                  <GraduationCap className="h-5 w-5" />
                </div>
                <div className="space-y-1">
                  <h2 className="text-sm font-semibold text-content-primary">
                    {isUnreconciled
                      ? 'University affiliation reconciliation required before adopting courses'
                      : 'Adopt a course first to build your subject catalog'}
                  </h2>
                  <p className="text-xs text-content-secondary">
                    {isUnreconciled
                      ? 'Standalone subject and lab creation requires an adopted central course. Once your college affiliation is reconciled and you adopt a course, you can add local subjects and labs here. Existing historical subjects remain visible below.'
                      : 'There are no adopted central courses yet. Adopt a course from the central university catalog first; then you can create and manage additional subjects and labs here. Existing historical subjects remain visible below.'}
                  </p>
                </div>
              </div>
              <Button
                type="button"
                size="sm"
                className="shrink-0"
                onClick={() => navigate('/college/academic/courses')}
              >
                Go to Courses
                <ArrowRight className="h-3.5 w-3.5 ml-1.5" />
              </Button>
            </div>
          </Card>
        )}

        <Alert variant="info">
          <span className="text-xs">
            Official subject identity is preserved even if your college uses a local assignment alias
            in a curriculum. Credits and marks are configured per curriculum assignment rather than
            at the catalog level.
          </span>
        </Alert>
        {bannerMsg && (
          <Alert variant="success">
            <div className="flex items-center justify-between gap-2">
              <span>{bannerMsg}</span>
              <button
                type="button"
                onClick={() => setBannerMsg(null)}
                className="text-xs underline"
              >
                Dismiss
              </button>
            </div>
          </Alert>
        )}

        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          <KpiCard
            label="Active Catalog Items"
            value={summary ? String(summary.activeSubjectsCount) : null}
            helperText="Active subjects, labs, projects & seminars"
            icon={BookOpen}
            tone="primary"
          />
          <KpiCard
            label="Matching Catalog Results"
            value={subjectsPage ? String(subjectsPage.totalElements) : null}
            helperText="Total entries matching current filters"
            icon={FlaskConical}
            tone="info"
          />
        </div>

        <Card>
          <div className="grid grid-cols-1 md:grid-cols-4 gap-3 items-end">
            <div className="md:col-span-2">
              <Input
                label="Search Catalog"
                value={search}
                onChange={(e) => {
                  setSearch(e.target.value);
                  setPage(0);
                }}
                placeholder="Search by subject/lab name or code..."
                leadingIcon={<Search className="h-4 w-4" />}
              />
            </div>
            <Select
              label="Academic Unit Type"
              options={UNIT_FILTER_OPTIONS}
              value={unitType}
              onChange={(e) => {
                setUnitType(e.target.value as AcademicUnitType | '');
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
                title="Reset Filters"
              >
                <RotateCcw className="h-4 w-4" />
              </Button>
            </div>
          </div>
        </Card>

        <Card title="Catalog Items">
          {isLoading ? (
            <div className="py-12 flex justify-center">
              <LoadingSpinner text="Loading catalog..." />
            </div>
          ) : isError ? (
            <ErrorState
              message={getAcademicErrorMessage(error, 'Failed to load subjects catalog.')}
              onRetry={() => refetch()}
            />
          ) : items.length === 0 ? (
            <EmptyState
              title="No catalog items found"
              description="Add subjects or labs to build your college's reusable academic catalog."
              action={
                <Button type="button" onClick={() => openCreate('THEORY')}>
                  Add Subject
                </Button>
              }
            />
          ) : (
            <div className="space-y-4">
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead className="border-b border-line text-xs uppercase text-content-secondary">
                    <tr>
                      <th className="py-3 pr-4">Subject / Lab</th>
                      <th className="py-3 pr-4">Code</th>
                      <th className="py-3 pr-4">Origin</th>
                      <th className="py-3 pr-4">Academic Unit Type</th>
                      <th className="py-3 pr-4">Status</th>
                      <th className="py-3 text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-line">
                    {items.map((item) => (
                      <tr key={item.id} className="hover:bg-subtle/40">
                        <td className="py-3 pr-4 font-medium text-content-primary">{item.name}</td>
                        <td className="py-3 pr-4 font-mono text-xs text-content-secondary">
                          {item.code}
                        </td>
                        <td className="py-3 pr-4">
                          {item.centralSubjectId != null ? (
                            <div className="space-y-0.5">
                              <StatusBadge label="Official" variant="info" />
                              {item.officialSubjectCode && (
                                <div className="font-mono text-[11px] text-content-secondary">
                                  Official: {item.officialSubjectCode}
                                </div>
                              )}
                            </div>
                          ) : (
                            <StatusBadge label="Local" variant="neutral" />
                          )}
                        </td>
                        <td className="py-3 pr-4">
                          <StatusBadge label={item.defaultUnitType} variant="info" />
                        </td>
                        <td className="py-3 pr-4">
                          <StatusBadge
                            label={item.status}
                            variant={item.status === 'ACTIVE' ? 'success' : 'neutral'}
                          />
                        </td>
                        <td className="py-3 text-right">
                          <div className="inline-flex items-center gap-2">
                            <Button
                              type="button"
                              size="sm"
                              variant="secondary"
                              onClick={() => openEdit(item)}
                            >
                              Edit
                            </Button>
                            <Button
                              type="button"
                              size="sm"
                              variant="secondary"
                              onClick={() => setStatusTarget(item)}
                            >
                              {item.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}
                            </Button>
                            <Button
                              type="button"
                              size="sm"
                              variant="danger"
                              onClick={() => setDeleteTarget(item)}
                            >
                              Delete
                            </Button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              <div className="flex items-center justify-between border-t border-line pt-3 text-xs text-content-secondary">
                <span>
                  Page {page + 1} of {Math.max(1, totalPages)} ({subjectsPage?.totalElements ?? 0} total)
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

      <SubjectCatalogFormModal
        isOpen={formOpen}
        onClose={() => setFormOpen(false)}
        subject={editingSubject}
        initialUnitType={formInitialUnit}
        onSubmitCreate={async (values) => {
          const created = await createSubject.mutateAsync(values);
          setBannerMsg(`Catalog item ${created.code} created.`);
        }}
        onSubmitUpdate={async (values, capturedVersion) => {
          if (!editingSubject) return;
          const updated = await updateSubject.mutateAsync({
            subjectId: editingSubject.id,
            payload: { ...values, expectedVersion: capturedVersion },
          });
          setBannerMsg(`Catalog item ${updated.code} updated.`);
        }}
        onRefreshAuthoritative={refetch}
        isPending={createSubject.isPending || updateSubject.isPending}
      />

      {statusTarget && (
        <AcademicConfirmModal
          isOpen={Boolean(statusTarget)}
          onClose={() => setStatusTarget(null)}
          title={
            statusTarget.status === 'ACTIVE'
              ? `Deactivate ${statusTarget.code}`
              : `Activate ${statusTarget.code}`
          }
          description={
            statusTarget.status === 'ACTIVE'
              ? 'Deactivating prevents new curriculum assignments while preserving existing historical curriculum usages.'
              : 'Activating makes this catalog item available for new curriculum assignments.'
          }
          confirmLabel={statusTarget.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}
          capturedVersion={statusTarget.version}
          latestVersion={statusTarget.version}
          onConfirm={async (capturedVersion) => {
            const nextStatus = statusTarget.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
            await updateSubjectStatus.mutateAsync({
              subjectId: statusTarget.id,
              payload: { status: nextStatus, expectedVersion: capturedVersion },
            });
            setBannerMsg(`Catalog item ${statusTarget.code} is now ${nextStatus}.`);
          }}
          onRefreshAuthoritative={refetch}
          isPending={updateSubjectStatus.isPending}
        />
      )}

      {deleteTarget && (
        <AcademicConfirmModal
          isOpen={Boolean(deleteTarget)}
          onClose={() => setDeleteTarget(null)}
          title={`Delete ${deleteTarget.code}`}
          description="Deletion succeeds only if no curriculum assignments reference this catalog item."
          confirmLabel="Delete"
          confirmVariant="danger"
          capturedVersion={deleteTarget.version}
          latestVersion={deleteTarget.version}
          onConfirm={async (capturedVersion) => {
            await deleteSubject.mutateAsync({
              subjectId: deleteTarget.id,
              expectedVersion: capturedVersion,
            });
            setBannerMsg(`Catalog item ${deleteTarget.code} deleted.`);
          }}
          onRefreshAuthoritative={refetch}
          isPending={deleteSubject.isPending}
        />
      )}
    </PageContainer>
  );
};
