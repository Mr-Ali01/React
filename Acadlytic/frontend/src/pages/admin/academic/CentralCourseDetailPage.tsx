import { requireSavedResponse } from '@/hooks/useFormFeedback';
import React, { useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  Archive,
  ArrowLeft,
  ChevronRight,
  Copy,
  Edit2,
  ExternalLink,
  Eye,
  Home,
  Plus,
  Send,
  ShieldCheck,
  Sparkles,
  Trash2,
} from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { EmptyState, StatusBadge } from '@/components/dashboard';
import { Alert, Button, Card, ErrorState, LoadingSpinner } from '@/components/ui';
import { CentralConfirmModal } from '@/components/central-academic/CentralConfirmModal';
import {
  CentralCourseFormModal,
  type CentralCourseFormValues,
} from '@/components/central-academic/CentralCourseFormModal';
import {
  CentralCurriculumFormModal,
  type CentralCurriculumFormValues,
} from '@/components/central-academic/CentralCurriculumFormModal';
import {
  CURRICULUM_STATUS_LABELS,
  DEGREE_TYPE_LABELS,
  formatSemestersDuration,
  getCentralAcademicErrorMessage,
  OFFERING_SCOPE_LABELS,
  RECORD_STATUS_LABELS,
  VERIFICATION_STATUS_LABELS,
} from '@/components/central-academic/centralAcademicLabels';
import {
  useCentralCourseById,
  useCentralCurricula,
  useCloneCentralCurriculum,
  useCreateCentralCurriculum,
  useDeleteDraftCentralCurriculum,
  useUniversities,
  useUpdateCentralCourse,
} from '@/hooks/useCentralAcademic';
import { centralAcademicService } from '@/services/centralAcademicService';
import { useQueryClient } from '@tanstack/react-query';
import { queryKeys } from '@/services/queryKeys';
import type { CentralCurriculumSummaryResponse } from '@/types/centralAcademic';

export const CentralCourseDetailPage: React.FC = () => {
  const { courseId } = useParams<{ courseId: string }>();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const numericId = Number(courseId);
  const isValidId = Number.isInteger(numericId) && numericId > 0;

  const {
    data: course,
    isLoading: coursesLoading,
    isError: courseIsError,
    error: courseError,
    refetch: refetchCourse,
  } = useCentralCourseById(numericId, isValidId);
  const { data: universitiesPage } = useUniversities({ page: 0, size: 100 });
  const universities = universitiesPage?.content ?? [];
  const university = useMemo(
    () => (course ? universities.find((u) => u.id === course.universityId) ?? null : null),
    [universities, course]
  );

  const {
    data: curricula,
    isLoading: curriculaLoading,
    isError,
    error,
    refetch,
  } = useCentralCurricula(numericId, isValidId);

  const updateCourse = useUpdateCentralCourse();
  const createCurriculum = useCreateCentralCurriculum(numericId);
  const cloneCurriculum = useCloneCentralCurriculum(numericId);
  const deleteDraftCurriculum = useDeleteDraftCentralCurriculum(numericId);

  const [isEditCourseOpen, setIsEditCourseOpen] = useState(false);
  const [isNewCurriculumOpen, setIsNewCurriculumOpen] = useState(false);
  const [lifecycleAction, setLifecycleAction] = useState<{
    type: 'verify' | 'publish' | 'archive' | 'platformDefault' | 'deleteDraft';
    curriculum: CentralCurriculumSummaryResponse;
  } | null>(null);
  const [isLifecycleSubmitting, setIsLifecycleSubmitting] = useState(false);
  const [feedback, setFeedback] = useState<{ type: 'success' | 'error'; message: string } | null>(
    null
  );

  if (!isValidId) {
    return (
      <PageContainer maxWidth="7xl">
        <ErrorState title="Invalid Course ID" message="The requested central course ID is invalid." />
      </PageContainer>
    );
  }

  if (coursesLoading || curriculaLoading) {
    return (
      <PageContainer maxWidth="7xl">
        <div className="py-16 flex flex-col items-center justify-center rounded-2xl border border-line bg-surface">
          <LoadingSpinner size="lg" />
          <p className="mt-3 text-sm text-content-secondary">Loading central course details...</p>
        </div>
      </PageContainer>
    );
  }

  if (courseIsError) {
    return (
      <PageContainer maxWidth="7xl">
        <ErrorState
          title="Failed to load central course"
          message={getCentralAcademicErrorMessage(courseError)}
          onRetry={() => refetchCourse()}
        />
      </PageContainer>
    );
  }

  if (!course) {
    return (
      <PageContainer maxWidth="7xl">
        <ErrorState
          title="Central Course Not Found"
          message="The requested central course could not be located."
        />
      </PageContainer>
    );
  }

  if (isError) {
    return (
      <PageContainer maxWidth="7xl">
        <ErrorState
          title="Failed to load curriculum versions"
          message={getCentralAcademicErrorMessage(error)}
          onRetry={() => refetch()}
        />
      </PageContainer>
    );
  }

  const versionList = curricula ?? [];
  const publishedCount = versionList.filter((v) => v.status === 'PUBLISHED').length;
  const draftCount = versionList.filter((v) => v.status === 'DRAFT').length;

  const handleEditCourse = async (values: CentralCourseFormValues) => {
    setFeedback(null);
    requireSavedResponse(await updateCourse.mutateAsync({
      id: course.id,
      payload: {
        name: values.name.trim(),
        variantName: values.variantName?.trim() || null,
        offeringScope: values.offeringScope,
        durationSemesters: values.durationSemesters,
        expectedVersion: course.version,
      },
    }));
  };

  const handleCreateCurriculum = async (values: CentralCurriculumFormValues) => {
    setFeedback(null);
    const created = requireSavedResponse(await createCurriculum.mutateAsync({
      versionLabel: values.versionLabel.trim(),
      schemeLabel: values.schemeLabel.trim(),
      academicYearRef: values.academicYearRef?.trim() || null,
      durationSemesters: values.durationSemesters,
      universityId: values.universityId ? Number(values.universityId) : null,
      platformDefault: Boolean(values.platformDefault),
      syllabusSourceTitle: values.syllabusSourceTitle?.trim() || null,
      syllabusSourceUrl: values.syllabusSourceUrl?.trim() || null,
    }));
    return created;
  };

  const handleCloneCurriculum = async (cur: CentralCurriculumSummaryResponse) => {
    setFeedback(null);
    try {
      const cloned = await cloneCurriculum.mutateAsync({
        curriculumId: cur.id,
        payload: {
          versionLabel: `${cur.versionLabel} Copy`,
          universityId: cur.universityId,
        },
      });
      navigate(`/admin/central-catalog/curricula/${cloned.id}`);
    } catch (err) {
      setFeedback({ type: 'error', message: getCentralAcademicErrorMessage(err) });
    }
  };

  const handleConfirmLifecycle = async () => {
    if (!lifecycleAction) return;
    setIsLifecycleSubmitting(true);
    setFeedback(null);
    const { type, curriculum } = lifecycleAction;
    try {
      const payload = { expectedCurriculumVersion: curriculum.version };
      if (type === 'verify') {
        await centralAcademicService.verifyCentralCurriculum(curriculum.id, payload);
      } else if (type === 'publish') {
        await centralAcademicService.publishCentralCurriculum(curriculum.id, payload);
      } else if (type === 'archive') {
        await centralAcademicService.archiveCentralCurriculum(curriculum.id, payload);
      } else if (type === 'platformDefault') {
        await centralAcademicService.markCentralCurriculumAsDefault(curriculum.id, payload);
      } else if (type === 'deleteDraft') {
        await deleteDraftCurriculum.mutateAsync({
          id: curriculum.id,
          expectedVersion: curriculum.version,
        });
      }
      await queryClient.invalidateQueries({
        queryKey: queryKeys.centralAcademic.courseCurricula(course.id),
      });
      await queryClient.invalidateQueries({
        queryKey: queryKeys.centralAcademic.coursesRoot(),
      });
      setLifecycleAction(null);
      const labelMap = {
        verify: 'verified',
        publish: 'published',
        archive: 'archived',
        platformDefault: 'marked as Platform Default',
        deleteDraft: 'deleted',
      } as const;
      setFeedback({
        type: 'success',
        message: `Template "${curriculum.versionLabel}" ${labelMap[type]} successfully.`,
      });
    } catch (err) {
      setLifecycleAction(null);
      setFeedback({ type: 'error', message: getCentralAcademicErrorMessage(err) });
    } finally {
      setIsLifecycleSubmitting(false);
    }
  };

  return (
    <PageContainer maxWidth="7xl">
      <div className="space-y-6">
        {/* Breadcrumb & Actions */}
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <div className="space-y-2">
            <nav
              aria-label="Breadcrumb"
              className="flex flex-wrap items-center gap-1.5 text-xs text-content-secondary"
            >
              <Link
                to="/admin/dashboard"
                className="inline-flex items-center gap-1 hover:text-content-primary"
              >
                <Home className="h-3.5 w-3.5" />
                <span>Central Academic</span>
              </Link>
              <ChevronRight className="h-3.5 w-3.5" />
              <Link to="/admin/central-catalog/courses" className="hover:text-content-primary">
                Central Courses
              </Link>
              <ChevronRight className="h-3.5 w-3.5" />
              <span className="font-semibold text-primary">{course.code}</span>
            </nav>

            <Link
              to="/admin/central-catalog/courses"
              className="inline-flex items-center gap-1.5 rounded-lg border border-line bg-surface px-3 py-1.5 text-xs font-medium text-content-primary hover:bg-subtle transition-colors"
            >
              <ArrowLeft className="h-3.5 w-3.5" />
              <span>Back to Central Courses</span>
            </Link>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <Button variant="outline" onClick={() => setIsEditCourseOpen(true)}>
              <Edit2 className="mr-1.5 h-3.5 w-3.5" />
              Edit Course
            </Button>
            <Button onClick={() => setIsNewCurriculumOpen(true)}>
              <Plus className="mr-1.5 h-4 w-4" />
              New Curriculum Version
            </Button>
          </div>
        </div>

        {feedback && (
          <Alert variant={feedback.type} onClose={() => setFeedback(null)}>
            {feedback.message}
          </Alert>
        )}

        {/* Course Identity + Overview */}
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
          <Card className="p-6 lg:col-span-2 space-y-4">
            <div className="flex items-start gap-4">
              <div className="flex h-14 w-14 shrink-0 items-center justify-center rounded-2xl bg-primary text-white font-bold text-sm">
                {course.code.slice(0, 6)}
              </div>
              <div className="space-y-1.5">
                <div className="flex flex-wrap items-center gap-2">
                  <h1 className="text-xl font-bold text-content-primary">
                    {course.code} — {course.name}
                  </h1>
                  <StatusBadge
                    variant={course.status === 'ACTIVE' ? 'success' : 'warning'}
                    label={RECORD_STATUS_LABELS[course.status]}
                  />
                </div>
                <div className="flex flex-wrap gap-x-4 gap-y-1 text-xs text-content-secondary">
                  <span>
                    {course.universityId != null ? 'University:' : 'Catalog Scope:'}{' '}
                    <strong className="text-content-primary">
                      {course.universityId != null
                        ? (university ? university.name : `University #${course.universityId}`)
                        : 'Global'}
                    </strong>
                  </span>
                  {course.universityId == null && (
                    <span>
                      Associated Universities:{' '}
                      <strong className="text-content-primary">
                        {course.universityMapped && course.mappedUniversityName
                          ? course.mappedUniversityName
                          : 'None'}
                      </strong>
                    </span>
                  )}
                  <span>
                    Family: <strong className="text-content-primary">{course.courseFamily}</strong>
                  </span>
                  {course.variantName && (
                    <span>
                      Variant: <strong className="text-content-primary">{course.variantName}</strong>
                    </span>
                  )}
                </div>
              </div>
            </div>

            <div className="grid grid-cols-1 gap-4 pt-3 border-t border-line sm:grid-cols-3 text-xs">
              <div>
                <div className="text-content-secondary">Degree Level</div>
                <div className="mt-0.5 font-semibold text-content-primary">
                  {DEGREE_TYPE_LABELS[course.degreeType]}
                </div>
              </div>
              <div>
                <div className="text-content-secondary">Offering Scope</div>
                <div className="mt-0.5 font-semibold text-content-primary">
                  {OFFERING_SCOPE_LABELS[course.offeringScope]}
                </div>
              </div>
              <div>
                <div className="text-content-secondary">Duration</div>
                <div className="mt-0.5 font-semibold text-content-primary">
                  {formatSemestersDuration(course.durationSemesters)}
                </div>
              </div>
            </div>
          </Card>

          <Card className="p-6 space-y-3">
            <h2 className="text-sm font-semibold text-content-primary">Course Overview</h2>
            <dl className="space-y-2 text-xs">
              <div className="flex justify-between">
                <dt className="text-content-secondary">Total Curriculum Versions</dt>
                <dd className="font-semibold text-content-primary">{versionList.length}</dd>
              </div>
              <div className="flex justify-between">
                <dt className="text-content-secondary">Published Versions</dt>
                <dd className="font-semibold text-emerald-600">{publishedCount}</dd>
              </div>
              <div className="flex justify-between">
                <dt className="text-content-secondary">Draft Versions</dt>
                <dd className="font-semibold text-amber-600">{draftCount}</dd>
              </div>
              <div className="flex justify-between">
                <dt className="text-content-secondary">Template Readiness</dt>
                <dd>
                  <StatusBadge
                    variant={course.curriculumReady ? 'success' : draftCount > 0 ? 'warning' : 'neutral'}
                    label={
                      course.curriculumReady
                        ? 'Ready for Adoption'
                        : draftCount > 0
                          ? 'Draft Pending'
                          : versionList.length === 0
                            ? 'No Curriculum'
                            : 'Not Ready'
                    }
                  />
                </dd>
              </div>
            </dl>
          </Card>
        </div>

        {/* Curriculum Version History */}
        <Card className="overflow-hidden">
          <div className="border-b border-line px-5 py-4 flex items-center justify-between">
            <div>
              <h2 className="text-base font-semibold text-content-primary">
                Curriculum Version History
              </h2>
              <p className="text-xs text-content-secondary">
                All central curriculum templates (DRAFT, PUBLISHED, ARCHIVED). Templates must be
                Verified Official or Platform Default and Published before college adoption.
              </p>
            </div>
          </div>

          {versionList.length === 0 ? (
            <div className="p-8">
              <EmptyState
                title="No curriculum versions yet"
                description="Create a draft central curriculum template to define semesters, subjects, and elective groups."
                action={
                  <Button onClick={() => setIsNewCurriculumOpen(true)}>
                    <Plus className="mr-1.5 h-4 w-4" />
                    New Curriculum Version
                  </Button>
                }
              />
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead className="border-b border-line bg-subtle/60 text-xs font-semibold uppercase tracking-wide text-content-secondary">
                  <tr>
                    <th className="px-4 py-3">Version</th>
                    <th className="px-4 py-3">Label &amp; Scheme</th>
                    <th className="px-4 py-3">Verification</th>
                    <th className="px-4 py-3">Lifecycle Status</th>
                    <th className="px-4 py-3">Syllabus Source</th>
                    <th className="px-4 py-3 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {versionList.map((cur) => (
                    <tr key={cur.id} className="hover:bg-subtle/40 transition-colors">
                      <td className="px-4 py-3">
                        <span className="rounded-md bg-primary/10 px-2 py-0.5 font-mono text-xs font-semibold text-primary">
                          v{cur.versionNumber}
                        </span>
                      </td>
                      <td className="px-4 py-3">
                        <div className="font-semibold text-content-primary">{cur.versionLabel}</div>
                        <div className="text-xs text-content-secondary">
                          Scope:{' '}
                          <span className="font-medium text-content-primary">
                            {cur.universityId != null
                              ? (universities.find((u) => u.id === cur.universityId)?.name ??
                                `University #${cur.universityId}`)
                              : 'Global'}
                          </span>{' '}
                          · Scheme: {cur.schemeLabel}
                          {cur.academicYearRef ? ` · AY ${cur.academicYearRef}` : ''} ·{' '}
                          {cur.durationSemesters} Semesters
                        </div>
                      </td>
                      <td className="px-4 py-3">
                        <StatusBadge
                          variant={
                            cur.verificationStatus === 'VERIFIED_OFFICIAL'
                              ? 'success'
                              : cur.verificationStatus === 'PLATFORM_DEFAULT'
                                ? 'info'
                                : 'warning'
                          }
                          label={VERIFICATION_STATUS_LABELS[cur.verificationStatus]}
                        />
                      </td>
                      <td className="px-4 py-3">
                        <StatusBadge
                          variant={
                            cur.status === 'PUBLISHED'
                              ? 'success'
                              : cur.status === 'DRAFT'
                                ? 'warning'
                                : 'neutral'
                          }
                          label={CURRICULUM_STATUS_LABELS[cur.status]}
                        />
                      </td>
                      <td className="px-4 py-3 text-xs text-content-secondary">
                        {cur.syllabusSourceTitle ? (
                          <div className="flex items-center gap-1">
                            <span>{cur.syllabusSourceTitle}</span>
                            {cur.syllabusSourceUrl && (
                              <a
                                href={cur.syllabusSourceUrl}
                                target="_blank"
                                rel="noreferrer"
                                className="text-primary hover:underline"
                                title="Open syllabus source"
                              >
                                <ExternalLink className="h-3.5 w-3.5" />
                              </a>
                            )}
                          </div>
                        ) : (
                          <span className="italic">Not specified</span>
                        )}
                      </td>
                      <td className="px-4 py-3 text-right">
                        <div className="inline-flex items-center gap-1.5">
                          <Button
                            size="sm"
                            variant="outline"
                            onClick={() =>
                              navigate(`/admin/central-catalog/curricula/${cur.id}`)
                            }
                          >
                            <Eye className="mr-1 h-3.5 w-3.5" />
                            {cur.status === 'DRAFT' ? 'Open Builder' : 'View'}
                          </Button>
                          {cur.status === 'DRAFT' &&
                            cur.verificationStatus === 'UNVERIFIED' && (
                              <>
                                {cur.universityId != null && (
                                  <Button
                                    size="sm"
                                    variant="outline"
                                    onClick={() =>
                                      setLifecycleAction({ type: 'verify', curriculum: cur })
                                    }
                                  >
                                    <ShieldCheck className="mr-1 h-3.5 w-3.5 text-emerald-600" />
                                    Verify
                                  </Button>
                                )}
                                <Button
                                  size="sm"
                                  variant="outline"
                                  onClick={() =>
                                    setLifecycleAction({ type: 'platformDefault', curriculum: cur })
                                  }
                                >
                                  <Sparkles className="mr-1 h-3.5 w-3.5 text-primary" />
                                  Platform Default
                                </Button>
                              </>
                            )}
                          {cur.status === 'DRAFT' &&
                            (cur.verificationStatus === 'VERIFIED_OFFICIAL' ||
                              cur.verificationStatus === 'PLATFORM_DEFAULT') && (
                              <Button
                                size="sm"
                                onClick={() =>
                                  setLifecycleAction({ type: 'publish', curriculum: cur })
                                }
                              >
                                <Send className="mr-1 h-3.5 w-3.5" />
                                Publish
                              </Button>
                            )}
                          {cur.status === 'DRAFT' && (
                            <Button
                              size="sm"
                              variant="outline"
                              onClick={() =>
                                setLifecycleAction({ type: 'deleteDraft', curriculum: cur })
                              }
                            >
                              <Trash2 className="mr-1 h-3.5 w-3.5 text-red-500" />
                              Delete
                            </Button>
                          )}
                          <Button
                            size="sm"
                            variant="outline"
                            onClick={() => void handleCloneCurriculum(cur)}
                            disabled={cloneCurriculum.isPending}
                          >
                            <Copy className="mr-1 h-3.5 w-3.5" />
                            Clone
                          </Button>
                          {cur.status === 'PUBLISHED' && (
                            <Button
                              size="sm"
                              variant="outline"
                              onClick={() =>
                                setLifecycleAction({ type: 'archive', curriculum: cur })
                              }
                            >
                              <Archive className="mr-1 h-3.5 w-3.5" />
                              Archive
                            </Button>
                          )}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </Card>
      </div>

      <CentralCourseFormModal
        isOpen={isEditCourseOpen}
        onClose={() => setIsEditCourseOpen(false)}
        universities={universities}
        initialCourse={course}
        onSubmit={handleEditCourse}
        isSubmitting={updateCourse.isPending}
      />

      <CentralCurriculumFormModal
        isOpen={isNewCurriculumOpen}
        onClose={() => setIsNewCurriculumOpen(false)}
        defaultDurationSemesters={course.durationSemesters}
        universities={universities}
        defaultUniversityId={course.universityId}
        onSubmit={handleCreateCurriculum}
        onSaved={(id) => navigate(`/admin/central-catalog/curricula/${id}`)}
        isSubmitting={createCurriculum.isPending}
      />

      <CentralConfirmModal
        isOpen={Boolean(lifecycleAction)}
        onClose={() => setLifecycleAction(null)}
        onConfirm={handleConfirmLifecycle}
        title={
          lifecycleAction?.type === 'verify'
            ? `Mark "${lifecycleAction.curriculum.versionLabel}" as Verified Official?`
            : lifecycleAction?.type === 'platformDefault'
              ? `Mark "${lifecycleAction.curriculum.versionLabel}" as Platform Default?`
              : lifecycleAction?.type === 'publish'
                ? `Publish "${lifecycleAction.curriculum.versionLabel}"?`
                : lifecycleAction?.type === 'deleteDraft'
                  ? `Delete draft "${lifecycleAction.curriculum.versionLabel}"?`
                  : `Archive "${lifecycleAction?.curriculum.versionLabel}"?`
        }
        message={
          lifecycleAction?.type === 'verify'
            ? 'Verification confirms this draft aligns with official university syllabus specifications.'
            : lifecycleAction?.type === 'platformDefault'
              ? 'Marking as Platform Default classifies this template as an Acadlytic-provided reference template (not official university certification), eligible for publication and college adoption.'
              : lifecycleAction?.type === 'publish'
                ? 'Publishing makes this template immutable and eligible for college adoption if all semesters and elective feasibility rules are complete.'
                : lifecycleAction?.type === 'deleteDraft'
                  ? 'Deleting this draft permanently removes it and all of its semesters, elective groups, and subject assignments.'
                  : 'Archiving marks this published template as historical so it is no longer offered for new adoptions.'
        }
        confirmLabel={
          lifecycleAction?.type === 'verify'
            ? 'Verify Official'
            : lifecycleAction?.type === 'platformDefault'
              ? 'Mark Platform Default'
              : lifecycleAction?.type === 'publish'
                ? 'Publish Template'
                : lifecycleAction?.type === 'deleteDraft'
                  ? 'Delete Draft'
                  : 'Archive Template'
        }
        confirmVariant={
          lifecycleAction?.type === 'archive' || lifecycleAction?.type === 'deleteDraft'
            ? 'danger'
            : 'primary'
        }
        isLoading={isLifecycleSubmitting}
      />
    </PageContainer>
  );
};
