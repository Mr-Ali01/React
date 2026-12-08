import React, { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { ArrowLeft, Building2, Clock, Copy, Edit, Plus, Trash2 } from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { EmptyState, StatusBadge } from '@/components/dashboard';
import { Alert, Button, Card, ErrorState, LoadingSpinner } from '@/components/ui';
import { AcademicConfirmModal } from '@/components/academic/AcademicConfirmModal';
import { AdoptTemplateModal } from '@/components/academic/AdoptTemplateModal';
import { CloneCurriculumModal } from '@/components/academic/CloneCurriculumModal';
import { CourseFormModal } from '@/components/academic/CourseFormModal';
import { CurriculumFormModal } from '@/components/academic/CurriculumFormModal';
import {
  getAcademicErrorMessage,
  useCentralCatalogCourses,
  useCourseDetail,
  useCourseMutations,
  useCurriculumCoordinator,
} from '@/hooks/useAcademic';
import { useOwnCollegeProfile } from '@/hooks/useCollegeProfile';
import type { CurriculumSummaryResponse } from '@/types/academic';

export const CourseDetailPage: React.FC = () => {
  const { courseId } = useParams<{ courseId: string }>();
  const numericCourseId = Number(courseId);
  const navigate = useNavigate();

  const {
    data: course,
    isLoading,
    isError,
    error,
    refetch,
  } = useCourseDetail(Number.isFinite(numericCourseId) ? numericCourseId : null);
  const { data: collegeProfile } = useOwnCollegeProfile();

  const { updateCourse, updateCourseStatus, deleteCourse } = useCourseMutations();
  const curriculumOps = useCurriculumCoordinator(null);
  const { data: centralCatalog } = useCentralCatalogCourses({}, Boolean(course));

  const [editCourseOpen, setEditCourseOpen] = useState(false);
  const [statusModalOpen, setStatusModalOpen] = useState(false);
  const [deleteCourseOpen, setDeleteCourseOpen] = useState(false);
  const [createCurrOpen, setCreateCurrOpen] = useState(false);
  const [adoptTemplateOpen, setAdoptTemplateOpen] = useState(false);
  const [editingCurr, setEditingCurr] = useState<CurriculumSummaryResponse | null>(null);
  const [cloningCurr, setCloningCurr] = useState<CurriculumSummaryResponse | null>(null);
  const [archivingCurr, setArchivingCurr] = useState<CurriculumSummaryResponse | null>(null);
  const [deletingCurr, setDeletingCurr] = useState<CurriculumSummaryResponse | null>(null);
  const [bannerMsg, setBannerMsg] = useState<string | null>(null);

  if (isLoading) {
    return (
      <PageContainer title="Course Details & Curriculum Versions">
        <div className="py-16 flex justify-center">
          <LoadingSpinner text="Loading course details..." />
        </div>
      </PageContainer>
    );
  }

  if (isError || !course) {
    return (
      <PageContainer title="Course Details & Curriculum Versions">
        <ErrorState
          message={getAcademicErrorMessage(error, 'Course not found.')}
          onRetry={() => refetch()}
        />
      </PageContainer>
    );
  }

  const isAdoptedCourse = Boolean(course?.centralCourseId != null);
  const matchedCentralCourse = course
    ? (centralCatalog ?? []).find((entry) =>
        course.centralCourseId != null
          ? entry.course.id === course.centralCourseId
          : entry.course.adopted && entry.course.code.toUpperCase() === course.code.toUpperCase()
      ) ?? null
    : null;
  const hasEligibleCentralTemplates = Boolean(
    matchedCentralCourse && matchedCentralCourse.publishedTemplates.length > 0
  );

  const isCourseActive = course.status === 'ACTIVE';
  const currentEditingCurr = editingCurr
    ? course.curricula.find((c) => c.id === editingCurr.id) ?? editingCurr
    : null;
  const currentCloningCurr = cloningCurr
    ? course.curricula.find((c) => c.id === cloningCurr.id) ?? cloningCurr
    : null;
  const currentArchivingCurr = archivingCurr
    ? course.curricula.find((c) => c.id === archivingCurr.id) ?? archivingCurr
    : null;
  const currentDeletingCurr = deletingCurr
    ? course.curricula.find((c) => c.id === deletingCurr.id) ?? deletingCurr
    : null;
  const totalCurricula = course.curricula.length;
  const publishedCount = course.curricula.filter((c) => c.status === 'PUBLISHED').length;
  const draftCount = course.curricula.filter((c) => c.status === 'DRAFT').length;
  const archivedCount = course.curricula.filter((c) => c.status === 'ARCHIVED').length;

  return (
    <PageContainer
      title="Course Details & Curriculum Versions"
      subtitle="Manage course information and all curriculum versions for this degree."
      breadcrumbs={[
        { label: 'Academic Management', href: '/college/academic/courses' },
        { label: 'Courses', href: '/college/academic/courses' },
        { label: course.code },
      ]}
      actions={
        <Link
          to="/college/academic/courses"
          className="inline-flex items-center gap-1.5 rounded-lg border border-line bg-surface px-3 py-1.5 text-xs font-medium text-content-primary hover:bg-subtle"
        >
          <ArrowLeft className="h-3.5 w-3.5" />
          Back to Courses
        </Link>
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

        {!isCourseActive && (
          <Alert variant="warning">
            This course is currently <strong>INACTIVE</strong>. Creating new curricula, cloning, and publishing are disabled, while existing drafts and historical versions remain accessible.
          </Alert>
        )}

        <Card>
          <div className="flex flex-col lg:flex-row lg:items-center lg:justify-between gap-4">
            <div className="space-y-2">
              <div className="flex flex-wrap items-center gap-2">
                <h2 className="text-xl font-bold text-content-primary">{course.name}</h2>
                <StatusBadge label={course.code} variant="neutral" />
                <StatusBadge label={course.degreeType} variant="info" />
                <StatusBadge
                  label={course.status}
                  variant={isCourseActive ? 'success' : 'neutral'}
                />
                {isAdoptedCourse ? (
                  <StatusBadge label="Adopted from Central Catalog" variant="info" />
                ) : (
                  <StatusBadge label="Legacy Course" variant="neutral" />
                )}
              </div>
              <div className="flex flex-wrap items-center gap-4 text-xs text-content-secondary">
                <span className="inline-flex items-center gap-1.5">
                  <Clock className="h-3.5 w-3.5" />
                  {course.durationSemesters} Semesters
                </span>
                {(course.sourceUniversityName || collegeProfile?.affiliatedUniversityName) && (
                  <span className="inline-flex items-center gap-1.5">
                    <Building2 className="h-3.5 w-3.5" />
                    {course.sourceUniversityName
                      ? `Source University: ${course.sourceUniversityName}${course.sourceUniversityCode ? ` (${course.sourceUniversityCode})` : ''}`
                      : `Affiliated University: ${collegeProfile?.affiliatedUniversityName}`}
                  </span>
                )}
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-2">
              <Button type="button" variant="secondary" onClick={() => setEditCourseOpen(true)}>
                <Edit className="h-3.5 w-3.5 mr-1.5" />
                Edit Course
              </Button>
              <Button type="button" variant="secondary" onClick={() => setStatusModalOpen(true)}>
                {isCourseActive ? 'Deactivate' : 'Activate'}
              </Button>
              {totalCurricula === 0 && (
                <Button type="button" variant="danger" onClick={() => setDeleteCourseOpen(true)}>
                  <Trash2 className="h-3.5 w-3.5 mr-1.5" />
                  Delete Course
                </Button>
              )}
              {isAdoptedCourse && (
                <Button
                  type="button"
                  variant="secondary"
                  disabled={!isCourseActive || !hasEligibleCentralTemplates}
                  onClick={() => setAdoptTemplateOpen(true)}
                >
                  <Plus className="h-4 w-4 mr-1.5" />
                  Adopt New Template
                </Button>
              )}
              {!isAdoptedCourse && (
                <Button
                  type="button"
                  disabled={!isCourseActive}
                  onClick={() => setCreateCurrOpen(true)}
                >
                  <Plus className="h-4 w-4 mr-1.5" />
                  Create Curriculum Version
                </Button>
              )}
            </div>
          </div>
        </Card>

        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <div className="lg:col-span-2">
            <Card
              title="Curriculum Versions"
              subtitle="All curriculum versions for this course, with lifecycle status and actions."
            >
              {course.curricula.length === 0 ? (
                <EmptyState
                  title="No curriculum versions yet"
                  description={
                    isAdoptedCourse
                      ? 'Adopt an eligible verified central curriculum template to start configuring semesters and subjects.'
                      : 'Create your first draft curriculum version to configure semesters, subjects, and credits.'
                  }
                  action={
                    isAdoptedCourse ? (
                      hasEligibleCentralTemplates ? (
                        <Button
                          type="button"
                          disabled={!isCourseActive}
                          onClick={() => setAdoptTemplateOpen(true)}
                        >
                          Adopt New Template
                        </Button>
                      ) : undefined
                    ) : (
                      <Button
                        type="button"
                        disabled={!isCourseActive}
                        onClick={() => setCreateCurrOpen(true)}
                      >
                        Create Curriculum Version
                      </Button>
                    )
                  }
                />
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-sm">
                    <thead className="border-b border-line text-xs uppercase text-content-secondary">
                      <tr>
                        <th className="py-3 pr-4">Version</th>
                        <th className="py-3 pr-4">Lifecycle Status</th>
                        <th className="py-3 pr-4">Published / Updated</th>
                        <th className="py-3 pr-4">Semesters</th>
                        <th className="py-3 text-right">Actions</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-line">
                      {course.curricula.map((curr) => (
                        <tr key={curr.id} className="hover:bg-subtle/40">
                          <td className="py-3 pr-4">
                            <div className="font-medium text-content-primary">
                              {curr.versionLabel}
                            </div>
                            <div className="font-mono text-xs text-content-secondary">
                              v{curr.versionNumber}
                              {curr.sourceCentralCurriculumId != null && (
                                <span>
                                  {' '}
                                  · Central Template #{curr.sourceCentralCurriculumId}
                                  {curr.sourceSchemeLabel ? ` (${curr.sourceSchemeLabel})` : ''}
                                </span>
                              )}
                            </div>
                          </td>
                          <td className="py-3 pr-4">
                            <StatusBadge
                              label={curr.status}
                              variant={
                                curr.status === 'PUBLISHED'
                                  ? 'success'
                                  : curr.status === 'DRAFT'
                                    ? 'warning'
                                    : 'neutral'
                              }
                            />
                          </td>
                          <td className="py-3 pr-4 text-xs text-content-secondary">
                            {curr.publishedAt ? (
                              <div>Published: {new Date(curr.publishedAt).toLocaleDateString()}</div>
                            ) : (
                              <div>Updated: {new Date(curr.updatedAt).toLocaleDateString()}</div>
                            )}
                          </td>
                          <td className="py-3 pr-4 text-content-primary">{curr.durationSemesters}</td>
                          <td className="py-3 text-right">
                            <div className="inline-flex flex-wrap justify-end gap-1.5">
                              <Button
                                type="button"
                                size="sm"
                                variant="secondary"
                                onClick={() =>
                                  navigate(
                                    `/college/academic/courses/${course.id}/curricula/${curr.id}`
                                  )
                                }
                              >
                                {curr.status === 'DRAFT' ? 'Open Builder' : 'View'}
                              </Button>
                              {curr.status === 'DRAFT' && (
                                <Button
                                  type="button"
                                  size="sm"
                                  variant="secondary"
                                  onClick={() => setEditingCurr(curr)}
                                >
                                  Edit
                                </Button>
                              )}
                              <Button
                                type="button"
                                size="sm"
                                variant="secondary"
                                disabled={!isCourseActive}
                                onClick={() => setCloningCurr(curr)}
                              >
                                <Copy className="h-3.5 w-3.5 mr-1" />
                                Clone
                              </Button>
                              {curr.status === 'PUBLISHED' && (
                                <Button
                                  type="button"
                                  size="sm"
                                  variant="secondary"
                                  onClick={() => setArchivingCurr(curr)}
                                >
                                  Archive
                                </Button>
                              )}
                              {curr.status === 'DRAFT' && (
                                <Button
                                  type="button"
                                  size="sm"
                                  variant="danger"
                                  onClick={() => setDeletingCurr(curr)}
                                >
                                  Delete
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

          <div className="space-y-4">
            <Card title="Course Summary">
              <div className="grid grid-cols-2 gap-3 text-xs">
                <div className="rounded-lg border border-line bg-subtle/40 p-3">
                  <div className="text-content-secondary">Total Curricula</div>
                  <div className="text-lg font-bold text-content-primary">{totalCurricula}</div>
                </div>
                <div className="rounded-lg border border-line bg-subtle/40 p-3">
                  <div className="text-content-secondary">Published</div>
                  <div className="text-lg font-bold text-emerald-600 dark:text-emerald-400">
                    {publishedCount}
                  </div>
                </div>
                <div className="rounded-lg border border-line bg-subtle/40 p-3">
                  <div className="text-content-secondary">Drafts</div>
                  <div className="text-lg font-bold text-amber-600 dark:text-amber-400">
                    {draftCount}
                  </div>
                </div>
                <div className="rounded-lg border border-line bg-subtle/40 p-3">
                  <div className="text-content-secondary">Archived</div>
                  <div className="text-lg font-bold text-content-secondary">{archivedCount}</div>
                </div>
              </div>
            </Card>

            <Card title="Lifecycle Guidance">
              <ul className="space-y-2 text-xs text-content-secondary">
                <li>
                  <strong className="text-content-primary">Draft:</strong> Freely configure semesters, subjects, labs, and elective groups.
                </li>
                <li>
                  <strong className="text-content-primary">Published:</strong> Read-only active version with frozen historical snapshots.
                </li>
                <li>
                  <strong className="text-content-primary">Archived:</strong> Historical read-only record unavailable for new enrollments.
                </li>
              </ul>
            </Card>
          </div>
        </div>
      </div>

      <CourseFormModal
        isOpen={editCourseOpen}
        onClose={() => setEditCourseOpen(false)}
        course={course}
        onSubmitCreate={async () => {}}
        onSubmitUpdate={async (values, capturedVersion) => {
          await updateCourse.mutateAsync({
            courseId: course.id,
            payload: { ...values, expectedVersion: capturedVersion },
          });
          setBannerMsg(`Course ${course.code} updated.`);
        }}
        onRefreshAuthoritative={refetch}
        isPending={updateCourse.isPending}
      />

      <AcademicConfirmModal
        isOpen={statusModalOpen}
        onClose={() => setStatusModalOpen(false)}
        title={isCourseActive ? `Deactivate ${course.code}` : `Activate ${course.code}`}
        description={
          isCourseActive
            ? 'Deactivating blocks new curriculum creation, cloning, and publication while preserving existing drafts and published versions.'
            : 'Activating enables new curriculum creation, cloning, and publication for this course.'
        }
        confirmLabel={isCourseActive ? 'Deactivate' : 'Activate'}
        capturedVersion={course.version}
        latestVersion={course.version}
        onConfirm={async (capturedVersion) => {
          const nextStatus = isCourseActive ? 'INACTIVE' : 'ACTIVE';
          await updateCourseStatus.mutateAsync({
            courseId: course.id,
            payload: { status: nextStatus, expectedVersion: capturedVersion },
          });
          setBannerMsg(`Course ${course.code} is now ${nextStatus}.`);
        }}
        onRefreshAuthoritative={refetch}
        isPending={updateCourseStatus.isPending}
      />

      <AcademicConfirmModal
        isOpen={deleteCourseOpen}
        onClose={() => setDeleteCourseOpen(false)}
        title={`Delete Course ${course.code}`}
        description="This permanently removes the unused course. Courses with curriculum versions cannot be deleted."
        confirmLabel="Delete Course"
        confirmVariant="danger"
        capturedVersion={course.version}
        latestVersion={course.version}
        onConfirm={async (capturedVersion) => {
          await deleteCourse.mutateAsync({
            courseId: course.id,
            expectedVersion: capturedVersion,
          });
          navigate('/college/academic/courses');
        }}
        onRefreshAuthoritative={refetch}
        isPending={deleteCourse.isPending}
      />

      <CurriculumFormModal
        isOpen={createCurrOpen}
        onClose={() => setCreateCurrOpen(false)}
        mode="create"
        onSubmitCreate={async (values) => {
          const created = await curriculumOps.createCurriculum.mutateAsync({
            courseId: course.id,
            payload: values,
          });
          navigate(`/college/academic/courses/${course.id}/curricula/${created.id}`);
        }}
        isPending={curriculumOps.createCurriculum.isPending}
      />

      {currentEditingCurr && (
        <CurriculumFormModal
          isOpen={Boolean(currentEditingCurr)}
          onClose={() => setEditingCurr(null)}
          mode="edit"
          initialData={currentEditingCurr}
          onSubmitUpdate={async (values, capturedVersion) => {
            await curriculumOps.updateDraftCurriculum.mutateAsync({
              id: currentEditingCurr.id,
              payload: { ...values, expectedCurriculumVersion: capturedVersion },
            });
            setBannerMsg(`Draft curriculum "${values.versionLabel}" updated.`);
          }}
          onRefreshAuthoritative={refetch}
          isPending={curriculumOps.updateDraftCurriculum.isPending}
        />
      )}

      <CloneCurriculumModal
        isOpen={Boolean(currentCloningCurr)}
        onClose={() => setCloningCurr(null)}
        source={currentCloningCurr}
        onSubmitClone={async (versionLabel, capturedSourceVersion) => {
          if (!currentCloningCurr) return;
          const cloned = await curriculumOps.cloneCurriculum.mutateAsync({
            id: currentCloningCurr.id,
            payload: { versionLabel, expectedSourceVersion: capturedSourceVersion },
          });
          navigate(`/college/academic/courses/${course.id}/curricula/${cloned.id}`);
        }}
        onRefreshAuthoritative={refetch}
        isPending={curriculumOps.cloneCurriculum.isPending}
      />

      {currentArchivingCurr && (
        <AcademicConfirmModal
          isOpen={Boolean(currentArchivingCurr)}
          onClose={() => setArchivingCurr(null)}
          title={`Archive ${currentArchivingCurr.versionLabel}`}
          description="Archived curricula remain historically readable but cannot be used for new enrollments."
          confirmLabel="Archive Curriculum"
          capturedVersion={currentArchivingCurr.version}
          latestVersion={currentArchivingCurr.version}
          onConfirm={async (capturedVersion) => {
            await curriculumOps.archiveCurriculum.mutateAsync({
              id: currentArchivingCurr.id,
              payload: { expectedCurriculumVersion: capturedVersion },
            });
            setBannerMsg(`Curriculum "${currentArchivingCurr.versionLabel}" archived.`);
          }}
          onRefreshAuthoritative={refetch}
          isPending={curriculumOps.archiveCurriculum.isPending}
        />
      )}

      {currentDeletingCurr && (
        <AcademicConfirmModal
          isOpen={Boolean(currentDeletingCurr)}
          onClose={() => setDeletingCurr(null)}
          title={`Delete Draft ${currentDeletingCurr.versionLabel}`}
          description="Deletes this draft curriculum and all of its semesters, elective groups, and assignments. Fails if another curriculum was cloned from it."
          confirmLabel="Delete Draft"
          confirmVariant="danger"
          capturedVersion={currentDeletingCurr.version}
          latestVersion={currentDeletingCurr.version}
          onConfirm={async (capturedVersion) => {
            await curriculumOps.deleteDraftCurriculum.mutateAsync({
              id: currentDeletingCurr.id,
              courseId: course.id,
              expectedCurriculumVersion: capturedVersion,
            });
            setBannerMsg(`Draft curriculum "${currentDeletingCurr.versionLabel}" deleted.`);
          }}
          onRefreshAuthoritative={refetch}
          isPending={curriculumOps.deleteDraftCurriculum.isPending}
        />
      )}

      <AdoptTemplateModal
        isOpen={adoptTemplateOpen}
        onClose={() => setAdoptTemplateOpen(false)}
        course={course}
        onAdopted={(created) => {
          setBannerMsg(
            `Adopted template "${created.versionLabel}" as an independent DRAFT curriculum.`
          );
          navigate(`/college/academic/courses/${course.id}/curricula/${created.id}`);
        }}
      />
    </PageContainer>
  );
};
