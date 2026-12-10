import React, { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  BookOpen,
  CheckCircle2,
  ChevronRight,
  Edit2,
  Eye,
  GraduationCap,
  Home,
  Layers,
  MapPin,
  Plus,
  Power,
  Trash2,
} from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { EmptyState, KpiCard, StatusBadge } from '@/components/dashboard';
import { Alert, Button, Card, ErrorState, LoadingSpinner } from '@/components/ui';
import { CentralConfirmModal } from '@/components/central-academic/CentralConfirmModal';
import {
  UniversityFormModal,
  type UniversityFormValues,
} from '@/components/central-academic/UniversityFormModal';
import {
  DEGREE_TYPE_LABELS,
  formatSemestersDuration,
  getCentralAcademicErrorMessage,
  OFFERING_SCOPE_LABELS,
  RECORD_STATUS_LABELS,
  UNIVERSITY_TYPE_LABELS,
} from '@/components/central-academic/centralAcademicLabels';
import {
  useAssociateUniversityCourse,
  useCentralCourses,
  useCentralSubjects,
  useRemoveUniversityCourseAssociation,
  useUniversityCourses,
  useUniversityDetail,
  useUpdateUniversity,
  useUpdateUniversityStatus,
} from '@/hooks/useCentralAcademic';

export const UniversityDetailPage: React.FC = () => {
  const { universityId } = useParams<{ universityId: string }>();
  const navigate = useNavigate();
  const numericId = Number(universityId);
  const isValidId = Number.isInteger(numericId) && numericId > 0;

  const { data: university, isLoading, isError, error, refetch } = useUniversityDetail(
    numericId,
    isValidId
  );
  const { data: coursesPage } = useCentralCourses({ universityId: numericId, page: 0, size: 50 }, isValidId);
  const { data: allGlobalCoursesPage } = useCentralCourses({ page: 0, size: 100, status: 'ACTIVE' }, isValidId);
  const { data: universityCourses = [] } = useUniversityCourses(numericId, isValidId);
  const { data: subjectsPage } = useCentralSubjects({ universityId: numericId, page: 0, size: 1 }, isValidId);

  const updateUniversity = useUpdateUniversity();
  const updateUniversityStatus = useUpdateUniversityStatus();
  const associateCourse = useAssociateUniversityCourse(numericId);
  const removeCourseAssociation = useRemoveUniversityCourseAssociation(numericId);

  const [isEditOpen, setIsEditOpen] = useState(false);
  const [isStatusModalOpen, setIsStatusModalOpen] = useState(false);
  const [selectedGlobalCourseId, setSelectedGlobalCourseId] = useState('');
  const [feedback, setFeedback] = useState<{ type: 'success' | 'error'; message: string } | null>(
    null
  );

  if (!isValidId) {
    return (
      <PageContainer maxWidth="7xl">
        <ErrorState title="Invalid University ID" message="The requested university ID is invalid." />
      </PageContainer>
    );
  }

  if (isLoading) {
    return (
      <PageContainer maxWidth="7xl">
        <div className="py-16 flex flex-col items-center justify-center rounded-2xl border border-line bg-surface">
          <LoadingSpinner size="lg" />
          <p className="mt-3 text-sm text-content-secondary">Loading university overview...</p>
        </div>
      </PageContainer>
    );
  }

  if (isError || !university) {
    return (
      <PageContainer maxWidth="7xl">
        <ErrorState
          title="Failed to load university"
          message={getCentralAcademicErrorMessage(error)}
          onRetry={() => refetch()}
        />
      </PageContainer>
    );
  }

  const courses = coursesPage?.content ?? [];
  const totalCourses = coursesPage?.totalElements ?? 0;
  const totalSubjects = subjectsPage?.totalElements ?? 0;
  const readyCoursesCount = courses.filter((c) => c.curriculumReady).length;
  const targetStatus = university.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';

  const handleEditSubmit = async (values: UniversityFormValues) => {
    setFeedback(null);
    await updateUniversity.mutateAsync({
      id: university.id,
      payload: {
        name: values.name.trim(),
        shortName: values.shortName?.trim() || null,
        location: values.location?.trim() || null,
        universityType: values.universityType,
        expectedVersion: university.version,
      },
    });
    setFeedback({ type: 'success', message: 'University details updated successfully.' });
  };

  const handleConfirmStatusChange = async () => {
    setFeedback(null);
    try {
      await updateUniversityStatus.mutateAsync({
        id: university.id,
        payload: {
          status: targetStatus,
          expectedVersion: university.version,
        },
      });
      setIsStatusModalOpen(false);
      setFeedback({
        type: 'success',
        message: `University status updated to ${RECORD_STATUS_LABELS[targetStatus]}.`,
      });
    } catch (err) {
      setIsStatusModalOpen(false);
      setFeedback({ type: 'error', message: getCentralAcademicErrorMessage(err) });
    }
  };

  return (
    <PageContainer maxWidth="7xl">
      <div className="space-y-6">
        {/* Breadcrumb & Back */}
        <div className="space-y-3">
          <nav
            aria-label="Breadcrumb"
            className="flex flex-wrap items-center gap-1.5 text-xs text-content-secondary"
          >
            <Link
              to="/admin/dashboard"
              className="inline-flex items-center gap-1 hover:text-content-primary transition-colors"
            >
              <Home className="h-3.5 w-3.5" />
              <span>Central Academic</span>
            </Link>
            <ChevronRight className="h-3.5 w-3.5" />
            <Link to="/admin/universities" className="hover:text-content-primary transition-colors">
              Universities
            </Link>
            <ChevronRight className="h-3.5 w-3.5" />
            <span className="font-semibold text-primary">{university.name}</span>
          </nav>

          <div>
            <Link
              to="/admin/universities"
              className="inline-flex items-center gap-1.5 rounded-lg border border-line bg-surface px-3 py-1.5 text-xs font-medium text-content-primary shadow-xs hover:bg-subtle transition-colors"
            >
              <ArrowLeft className="h-3.5 w-3.5" />
              <span>Back to Universities</span>
            </Link>
          </div>
        </div>

        {feedback && (
          <Alert variant={feedback.type} onClose={() => setFeedback(null)}>
            {feedback.message}
          </Alert>
        )}

        {/* Identity Card */}
        <Card className="p-6">
          <div className="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
            <div className="flex items-start gap-4">
              <div className="flex h-14 w-14 shrink-0 items-center justify-center rounded-2xl bg-primary/10 text-primary">
                <GraduationCap className="h-7 w-7" />
              </div>
              <div className="space-y-1.5">
                <div className="flex flex-wrap items-center gap-2">
                  <h1 className="text-2xl font-bold text-content-primary">{university.name}</h1>
                  <span className="rounded-md bg-primary/10 px-2 py-0.5 font-mono text-xs font-semibold text-primary">
                    {university.code}
                  </span>
                  <span className="rounded-md border border-line bg-subtle px-2 py-0.5 text-xs font-medium text-content-secondary">
                    {UNIVERSITY_TYPE_LABELS[university.universityType]}
                  </span>
                  <StatusBadge
                    variant={university.status === 'ACTIVE' ? 'success' : 'warning'}
                    label={RECORD_STATUS_LABELS[university.status]}
                  />
                </div>
                <div className="flex flex-wrap items-center gap-4 text-xs text-content-secondary">
                  {university.shortName && <span>Short Name: {university.shortName}</span>}
                  {university.location && (
                    <span className="inline-flex items-center gap-1">
                      <MapPin className="h-3.5 w-3.5" />
                      {university.location}
                    </span>
                  )}
                </div>
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-2">
              <Button variant="outline" onClick={() => setIsEditOpen(true)}>
                <Edit2 className="mr-1.5 h-3.5 w-3.5" />
                Edit University
              </Button>
              <Button variant="outline" onClick={() => setIsStatusModalOpen(true)}>
                <Power className="mr-1.5 h-3.5 w-3.5" />
                {university.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}
              </Button>
              <Button
                onClick={() =>
                  navigate(`/admin/central-catalog/courses?universityId=${university.id}`)
                }
              >
                <Layers className="mr-1.5 h-4 w-4" />
                View Central Courses
              </Button>
            </div>
          </div>
        </Card>

        {/* Authoritative Academic Summary */}
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
          <KpiCard
            label="Central Courses"
            value={totalCourses}
            icon={Layers}
            tone="primary"
          />
          <KpiCard
            label="Central Subjects"
            value={totalSubjects}
            icon={BookOpen}
            tone="success"
          />
          <KpiCard
            label="Curriculum-Ready Courses"
            value={readyCoursesCount}
            icon={CheckCircle2}
            tone="info"
          />
        </div>

        <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
          {/* Catalog Readiness Snapshot */}
          <Card className="lg:col-span-2 overflow-hidden">
            <div className="flex items-center justify-between border-b border-line px-5 py-4">
              <div>
                <h2 className="text-base font-semibold text-content-primary">
                  Catalog Readiness Snapshot
                </h2>
                <p className="text-xs text-content-secondary">
                  Central courses belonging to {university.name} and their template readiness.
                </p>
              </div>
              <div className="flex items-center gap-2">
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() =>
                    navigate(`/admin/central-catalog/subjects?universityId=${university.id}`)
                  }
                >
                  <BookOpen className="mr-1.5 h-3.5 w-3.5" />
                  Central Subjects
                </Button>
              </div>
            </div>

            {courses.length === 0 ? (
              <div className="p-8">
                <EmptyState
                  title="No central courses yet"
                  description="Create central courses under this university to define curriculum templates."
                  action={
                    <Button
                      onClick={() =>
                        navigate(`/admin/central-catalog/courses?universityId=${university.id}`)
                      }
                    >
                      Go to Central Courses
                    </Button>
                  }
                />
              </div>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead className="border-b border-line bg-subtle/60 text-xs font-semibold uppercase tracking-wide text-content-secondary">
                    <tr>
                      <th className="px-4 py-3">Course</th>
                      <th className="px-4 py-3">Degree</th>
                      <th className="px-4 py-3">Offering Scope</th>
                      <th className="px-4 py-3">Readiness</th>
                      <th className="px-4 py-3 text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-line">
                    {courses.map((c) => (
                      <tr key={c.id} className="hover:bg-subtle/40 transition-colors">
                        <td className="px-4 py-3">
                          <div className="font-semibold text-content-primary">{c.name}</div>
                          <div className="text-xs text-content-secondary">
                            {c.code} · {formatSemestersDuration(c.durationSemesters)}
                          </div>
                        </td>
                        <td className="px-4 py-3 text-xs">{DEGREE_TYPE_LABELS[c.degreeType]}</td>
                        <td className="px-4 py-3 text-xs">
                          {OFFERING_SCOPE_LABELS[c.offeringScope]}
                        </td>
                        <td className="px-4 py-3">
                          <StatusBadge
                            variant={c.curriculumReady ? 'success' : 'warning'}
                            label={c.curriculumReady ? 'Ready for Adoption' : 'No Ready Template'}
                          />
                        </td>
                        <td className="px-4 py-3 text-right">
                          <Button
                            size="sm"
                            variant="outline"
                            onClick={() => navigate(`/admin/central-catalog/courses/${c.id}`)}
                          >
                            <Eye className="mr-1.5 h-3.5 w-3.5" />
                            View
                          </Button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Card>

          {/* Profile & Lifecycle Guidance */}
          <div className="space-y-4">
            <Card className="p-5 space-y-3">
              <h3 className="text-sm font-semibold text-content-primary">University Profile</h3>
              <dl className="space-y-2 text-xs">
                <div className="flex justify-between gap-2">
                  <dt className="text-content-secondary">Code</dt>
                  <dd className="font-mono font-semibold text-content-primary">{university.code}</dd>
                </div>
                <div className="flex justify-between gap-2">
                  <dt className="text-content-secondary">Short Name</dt>
                  <dd className="font-medium text-content-primary">
                    {university.shortName || '—'}
                  </dd>
                </div>
                <div className="flex justify-between gap-2">
                  <dt className="text-content-secondary">Type</dt>
                  <dd className="font-medium text-content-primary">
                    {UNIVERSITY_TYPE_LABELS[university.universityType]}
                  </dd>
                </div>
                <div className="flex justify-between gap-2">
                  <dt className="text-content-secondary">Location</dt>
                  <dd className="font-medium text-content-primary">{university.location || '—'}</dd>
                </div>
                <div className="flex justify-between gap-2">
                  <dt className="text-content-secondary">Record Version</dt>
                  <dd className="font-mono text-content-primary">v{university.version}</dd>
                </div>
              </dl>
            </Card>

            <Card className="p-5 space-y-4">
              <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
                <div>
                  <h3 className="text-sm font-semibold text-content-primary">
                    Associated Global Courses ({universityCourses.length})
                  </h3>
                  <p className="text-xs text-content-secondary">
                    Associate reusable global courses with this university without duplicating course master records.
                  </p>
                </div>
                <div className="flex items-center gap-2">
                  <select
                    aria-label="Select global course to associate"
                    value={selectedGlobalCourseId}
                    onChange={(e) => setSelectedGlobalCourseId(e.target.value)}
                    className="rounded-lg border border-line bg-surface px-2.5 py-1.5 text-xs text-content-primary"
                  >
                    <option value="">Select global course...</option>
                    {(allGlobalCoursesPage?.content ?? [])
                      .filter((gc) => !universityCourses.some((uc) => uc.centralCourseId === gc.id))
                      .map((gc) => (
                        <option key={gc.id} value={String(gc.id)}>
                          {gc.code} — {gc.name}
                        </option>
                      ))}
                  </select>
                  <Button
                    size="sm"
                    disabled={!selectedGlobalCourseId || associateCourse.isPending}
                    isLoading={associateCourse.isPending}
                    onClick={async () => {
                      if (!selectedGlobalCourseId) return;
                      setFeedback(null);
                      try {
                        await associateCourse.mutateAsync({
                          centralCourseId: Number(selectedGlobalCourseId),
                        });
                        setSelectedGlobalCourseId('');
                        setFeedback({
                          type: 'success',
                          message: 'Course associated with university successfully.',
                        });
                      } catch (err) {
                        setFeedback({
                          type: 'error',
                          message: getCentralAcademicErrorMessage(err),
                        });
                      }
                    }}
                  >
                    <Plus className="mr-1 h-3.5 w-3.5" />
                    Associate
                  </Button>
                </div>
              </div>
              {universityCourses.length > 0 && (
                <div className="divide-y divide-line rounded-lg border border-line">
                  {universityCourses.map((uc) => (
                    <div
                      key={uc.id}
                      className="flex items-center justify-between gap-3 px-3 py-2 text-xs"
                    >
                      <div>
                        <span className="font-mono font-semibold text-primary">
                          {uc.courseCode ?? `#${uc.centralCourseId}`}
                        </span>{' '}
                        <span className="font-medium text-content-primary">
                          {uc.courseName ?? 'Global Course'}
                        </span>
                        {uc.sourceCourseCode && (
                          <span className="ml-2 text-content-secondary">
                            (Source: {uc.sourceCourseCode})
                          </span>
                        )}
                      </div>
                      <div className="flex items-center gap-2">
                        <StatusBadge
                          variant={uc.status === 'ACTIVE' ? 'success' : 'neutral'}
                          label={RECORD_STATUS_LABELS[uc.status]}
                        />
                        <Button
                          size="sm"
                          variant="outline"
                          disabled={removeCourseAssociation.isPending}
                          onClick={async () => {
                            setFeedback(null);
                            try {
                              await removeCourseAssociation.mutateAsync(uc.id);
                              setFeedback({
                                type: 'success',
                                message: 'Course association removed.',
                              });
                            } catch (err) {
                              setFeedback({
                                type: 'error',
                                message: getCentralAcademicErrorMessage(err),
                              });
                            }
                          }}
                        >
                          <Trash2 className="h-3.5 w-3.5 text-red-500" />
                        </Button>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </Card>

            <Card className="p-5 space-y-2">
              <h3 className="text-sm font-semibold text-content-primary">Lifecycle Guidance</h3>
              <ul className="space-y-2 text-xs text-content-secondary list-disc pl-4">
                <li>Universities support ACTIVE and INACTIVE states.</li>
                <li>
                  Deactivating a university prevents new central course creation and college
                  adoption for that university.
                </li>
                <li>
                  Central curriculum templates must be marked VERIFIED_OFFICIAL and PUBLISHED before
                  affiliated colleges can adopt them.
                </li>
              </ul>
            </Card>
          </div>
        </div>
      </div>

      <UniversityFormModal
        isOpen={isEditOpen}
        onClose={() => setIsEditOpen(false)}
        initialUniversity={university}
        onSubmit={handleEditSubmit}
        isSubmitting={updateUniversity.isPending}
      />

      <CentralConfirmModal
        isOpen={isStatusModalOpen}
        onClose={() => setIsStatusModalOpen(false)}
        onConfirm={handleConfirmStatusChange}
        title={targetStatus === 'INACTIVE' ? 'Deactivate University?' : 'Activate University?'}
        message={
          targetStatus === 'INACTIVE'
            ? `Deactivating ${university.name} blocks new central catalog creation and new college adoptions under this university.`
            : `Activating ${university.name} allows central catalog management and college course adoption.`
        }
        confirmLabel={targetStatus === 'INACTIVE' ? 'Deactivate' : 'Activate'}
        confirmVariant={targetStatus === 'INACTIVE' ? 'danger' : 'primary'}
        isLoading={updateUniversityStatus.isPending}
      />
    </PageContainer>
  );
};
