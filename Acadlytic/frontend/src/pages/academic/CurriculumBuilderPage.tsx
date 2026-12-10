import React, { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  Archive,
  ArrowLeft,
  ChevronDown,
  ChevronRight,
  Copy,
  Edit,
  FlaskConical,
  Layers,
  Plus,
  RefreshCw,
  Send,
  Trash2,
} from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { EmptyState, StatusBadge } from '@/components/dashboard';
import { Alert, Button, Card, ErrorState, LoadingSpinner } from '@/components/ui';
import { AcademicConfirmModal } from '@/components/academic/AcademicConfirmModal';
import { CloneCurriculumModal } from '@/components/academic/CloneCurriculumModal';
import { CurriculumFormModal } from '@/components/academic/CurriculumFormModal';
import { CurriculumReadinessPanel } from '@/components/academic/CurriculumReadinessPanel';
import { CurriculumSubjectAssignmentModal } from '@/components/academic/CurriculumSubjectAssignmentModal';
import { ElectiveGroupFormModal } from '@/components/academic/ElectiveGroupFormModal';
import { PublishCurriculumReviewModal } from '@/components/academic/PublishCurriculumReviewModal';
import { SemesterFormModal } from '@/components/academic/SemesterFormModal';
import {
  getAcademicErrorMessage,
  useCourseDetail,
  useCurriculumCoordinator,
  useCurriculumDetail,
} from '@/hooks/useAcademic';
import type {
  AcademicUnitType,
  CurriculumSubjectResponse,
  ElectiveGroupResponse,
  SemesterDetailResponse,
} from '@/types/academic';

export const CurriculumBuilderPage: React.FC = () => {
  const { courseId, curriculumId } = useParams<{ courseId: string; curriculumId: string }>();
  const numericCourseId = Number(courseId);
  const numericCurriculumId = Number(curriculumId);
  const navigate = useNavigate();

  const {
    data: curriculum,
    isLoading,
    error,
    refetch,
  } = useCurriculumDetail(Number.isFinite(numericCurriculumId) ? numericCurriculumId : null);
  const { data: parentCourse } = useCourseDetail(
    Number.isFinite(numericCourseId) ? numericCourseId : null
  );

  const ops = useCurriculumCoordinator(curriculum?.id ?? null);
  const isAdoptedCurriculum = Boolean(curriculum?.sourceCentralCurriculumId);

  const [selectedSemId, setSelectedSemId] = useState<number | null>(null);
  const [expandedGroups, setExpandedGroups] = useState<Record<number, boolean>>({});
  const [bannerMsg, setBannerMsg] = useState<string | null>(null);

  // Modals
  const [editDraftOpen, setEditDraftOpen] = useState(false);
  const [cloneOpen, setCloneOpen] = useState(false);
  const [publishOpen, setPublishOpen] = useState(false);
  const [reopenOpen, setReopenOpen] = useState(false);
  const [archiveOpen, setArchiveOpen] = useState(false);
  const [deleteDraftOpen, setDeleteDraftOpen] = useState(false);
  const [refreshOpen, setRefreshOpen] = useState(false);

  const [semModalOpen, setSemModalOpen] = useState(false);
  const [editingSem, setEditingSem] = useState<SemesterDetailResponse | null>(null);
  const [deletingSem, setDeletingSem] = useState<SemesterDetailResponse | null>(null);

  const [assignModalOpen, setAssignModalOpen] = useState(false);
  const [assignInitialUnit, setAssignInitialUnit] = useState<AcademicUnitType>('THEORY');
  const [editingAssignment, setEditingAssignment] = useState<CurriculumSubjectResponse | null>(
    null
  );
  const [removingAssignment, setRemovingAssignment] = useState<CurriculumSubjectResponse | null>(
    null
  );

  const [groupModalOpen, setGroupModalOpen] = useState(false);
  const [editingGroup, setEditingGroup] = useState<ElectiveGroupResponse | null>(null);
  const [deletingGroup, setDeletingGroup] = useState<ElectiveGroupResponse | null>(null);

  // Preserve selected semester across mutations, falling back safely if removed
  useEffect(() => {
    if (!curriculum || curriculum.semesters.length === 0) {
      setSelectedSemId(null);
      return;
    }
    if (!selectedSemId || !curriculum.semesters.some((s) => s.id === selectedSemId)) {
      setSelectedSemId(curriculum.semesters[0].id);
    }
  }, [curriculum, selectedSemId]);

  const activeSemester = useMemo(
    () => curriculum?.semesters.find((s) => s.id === selectedSemId) ?? null,
    [curriculum, selectedSemId]
  );

  if (isLoading) {
    return (
      <PageContainer title="Curriculum Builder">
        <div className="py-16 flex justify-center">
          <LoadingSpinner text="Loading curriculum builder..." />
        </div>
      </PageContainer>
    );
  }

  if (!curriculum) {
    return (
      <PageContainer title="Curriculum Builder">
        <ErrorState
          message={getAcademicErrorMessage(error, 'Curriculum not found.')}
          onRetry={() => refetch()}
        />
      </PageContainer>
    );
  }

  if (curriculum.courseId !== numericCourseId) {
    return (
      <PageContainer title="Curriculum Builder">
        <ErrorState
          message="The requested curriculum does not belong to the specified course."
          onRetry={() => navigate(`/college/academic/courses/${curriculum.courseId}/curricula/${curriculum.id}`)}
        />
      </PageContainer>
    );
  }

  const isDraft = curriculum.status === 'DRAFT';
  const isPublished = curriculum.status === 'PUBLISHED';
  const isCourseActive = parentCourse ? parentCourse.status === 'ACTIVE' : true;
  const isRefreshStale = ops.isRefreshStale;
  const mutating = ops.isMutating || isRefreshStale;

  const configuredNumbers = new Set(curriculum.semesters.map((s) => s.semesterNumber));
  const missingNumbers = Array.from(
    { length: curriculum.durationSemesters },
    (_, i) => i + 1
  ).filter((n) => !configuredNumbers.has(n));
  const nextSuggestedSemNumber = missingNumbers[0] ?? 1;

  const nonElectiveAssignments = activeSemester
    ? activeSemester.subjects.filter((s) => s.requirementType !== 'ELECTIVE')
    : [];

  const currentEditingSem = editingSem
    ? curriculum.semesters.find((s) => s.id === editingSem.id) ?? editingSem
    : null;
  const currentEditingAssignment =
    editingAssignment && activeSemester
      ? activeSemester.subjects.find((s) => s.id === editingAssignment.id) ?? editingAssignment
      : null;
  const currentEditingGroup =
    editingGroup && activeSemester
      ? activeSemester.electiveGroups.find((g) => g.id === editingGroup.id) ?? editingGroup
      : null;

  const toggleGroup = (groupId: number) =>
    setExpandedGroups((prev) => ({ ...prev, [groupId]: !(prev[groupId] ?? true) }));

  return (
    <PageContainer
      title={`${curriculum.snapshotCourseCode} — ${curriculum.versionLabel} (v${curriculum.versionNumber})`}
      subtitle="Configure semesters, subject and lab assignments, credits, marks, and elective groups."
      breadcrumbs={[
        { label: 'Academic Management', href: '/college/academic/courses' },
        { label: 'Courses', href: '/college/academic/courses' },
        { label: curriculum.snapshotCourseCode, href: `/college/academic/courses/${curriculum.courseId}` },
        { label: 'Curriculum Builder' },
      ]}
      actions={
        <Link
          to={`/college/academic/courses/${curriculum.courseId}`}
          className="inline-flex items-center gap-1.5 rounded-lg border border-line bg-surface px-3 py-1.5 text-xs font-medium text-content-primary hover:bg-subtle"
        >
          <ArrowLeft className="h-3.5 w-3.5" />
          Back to Course
        </Link>
      }
    >
      <div className="space-y-6">
        {isRefreshStale && (
          <Alert variant="warning">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <span>
                Your last change was saved on the server, but refreshing the latest curriculum failed. Editing, cloning, and publishing are paused until authoritative state is restored.
              </span>
              <Button
                type="button"
                size="sm"
                variant="secondary"
                onClick={async () => {
                  const res = await refetch();
                  if (!res.isError && res.data) {
                    ops.clearRefreshFailed(res.data.id);
                  }
                }}
              >
                <RefreshCw className="h-3.5 w-3.5 mr-1.5" />
                Refresh Authoritative Curriculum
              </Button>
            </div>
          </Alert>
        )}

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

        {!isDraft && (
          <Alert variant="info">
            This curriculum is <strong>{curriculum.status}</strong> and structurally read-only. Historical snapshots and credit configurations are preserved; clone to create a new editable draft.
          </Alert>
        )}

        {isDraft && !isCourseActive && (
          <Alert variant="warning">
            Parent course is <strong>INACTIVE</strong>. You may still edit this draft and refresh snapshots, but publishing and cloning are blocked until the course is reactivated.
          </Alert>
        )}

        {isAdoptedCurriculum && (
          <Alert variant="info">
            <span className="text-xs">
              Adopted from Central Template #{curriculum.sourceCentralCurriculumId}
              {curriculum.sourceSchemeLabel ? ` (${curriculum.sourceSchemeLabel})` : ''}. You may
              freely customize credits, marks, subject assignments, and elective groups in this
              college draft without affecting the central catalog.
            </span>
          </Alert>
        )}

        {/* Header Summary & Actions */}
        <Card>
          <div className="flex flex-col xl:flex-row xl:items-center xl:justify-between gap-4">
            <div className="flex flex-wrap items-center gap-2 text-xs">
              <StatusBadge
                label={curriculum.status}
                variant={isPublished ? 'success' : isDraft ? 'warning' : 'neutral'}
              />
              <StatusBadge label={curriculum.snapshotDegreeType} variant="info" />
              <StatusBadge label={`${curriculum.durationSemesters} Semesters`} variant="neutral" />
              <span className="font-mono text-content-secondary">
                {curriculum.snapshotCourseName} • Rev v{curriculum.version}
              </span>
            </div>

            <div className="flex flex-wrap items-center gap-2">
              {isDraft && (
                <>
                  <Button
                    type="button"
                    size="sm"
                    variant="secondary"
                    disabled={mutating}
                    onClick={() => setEditDraftOpen(true)}
                  >
                    <Edit className="h-3.5 w-3.5 mr-1.5" />
                    Edit Draft
                  </Button>
                  <Button
                    type="button"
                    size="sm"
                    variant="secondary"
                    disabled={mutating}
                    onClick={() => setRefreshOpen(true)}
                  >
                    <RefreshCw className="h-3.5 w-3.5 mr-1.5" />
                    Refresh Snapshots
                  </Button>
                </>
              )}
              <Button
                type="button"
                size="sm"
                variant="secondary"
                disabled={mutating || !isCourseActive}
                onClick={() => setCloneOpen(true)}
              >
                <Copy className="h-3.5 w-3.5 mr-1.5" />
                Clone Curriculum
              </Button>
              {isDraft && (
                <>
                  <Button
                    type="button"
                    size="sm"
                    disabled={mutating || !isCourseActive}
                    onClick={() => setPublishOpen(true)}
                  >
                    <Send className="h-3.5 w-3.5 mr-1.5" />
                    Publish Curriculum
                  </Button>
                  <Button
                    type="button"
                    size="sm"
                    variant="danger"
                    disabled={mutating}
                    onClick={() => setDeleteDraftOpen(true)}
                  >
                    <Trash2 className="h-3.5 w-3.5 mr-1.5" />
                    Delete Draft
                  </Button>
                </>
              )}
              {isPublished && (
                <>
                  <Button
                    type="button"
                    size="sm"
                    variant="secondary"
                    disabled={mutating}
                    onClick={() => setReopenOpen(true)}
                  >
                    <RefreshCw className="h-3.5 w-3.5 mr-1.5" />
                    Reopen as Draft
                  </Button>
                  <Button
                    type="button"
                    size="sm"
                    variant="secondary"
                    disabled={mutating}
                    onClick={() => setArchiveOpen(true)}
                  >
                    <Archive className="h-3.5 w-3.5 mr-1.5" />
                    Archive
                  </Button>
                </>
              )}
            </div>
          </div>
        </Card>

        {/* Three-Panel Workspace */}
        <div className="grid grid-cols-1 xl:grid-cols-12 gap-6 items-start">
          {/* Left Panel: Semesters */}
          <div className="xl:col-span-3 space-y-4">
            <Card
              title="Semesters"
              subtitle={`${curriculum.semesters.length} of ${curriculum.durationSemesters} configured`}
            >
              <div className="space-y-2">
                {curriculum.semesters.map((sem) => {
                  const selected = sem.id === activeSemester?.id;
                  return (
                    <div
                      key={sem.id}
                      className={`flex items-center justify-between rounded-lg border px-3 py-2 text-xs transition-colors ${
                        selected
                          ? 'border-primary bg-primary/10 text-primary font-semibold'
                          : 'border-line bg-surface text-content-primary hover:bg-subtle'
                      }`}
                    >
                      <button
                        type="button"
                        onClick={() => setSelectedSemId(sem.id)}
                        className="flex-1 text-left"
                      >
                        <div>Semester {sem.semesterNumber}</div>
                        <div className="text-[11px] font-normal text-content-secondary">
                          {sem.name} • {sem.subjects.length} unit(s)
                        </div>
                      </button>
                      {isDraft && (
                        <div className="flex items-center gap-1 ml-2">
                          <button
                            type="button"
                            disabled={mutating}
                            onClick={() => {
                              setEditingSem(sem);
                              setSemModalOpen(true);
                            }}
                            title="Edit Semester"
                            className="p-1 rounded hover:bg-line text-content-secondary"
                          >
                            <Edit className="h-3.5 w-3.5" />
                          </button>
                          <button
                            type="button"
                            disabled={mutating}
                            onClick={() => setDeletingSem(sem)}
                            title="Delete Semester"
                            className="p-1 rounded hover:bg-line text-rose-600 dark:text-rose-400"
                          >
                            <Trash2 className="h-3.5 w-3.5" />
                          </button>
                        </div>
                      )}
                    </div>
                  );
                })}

                {missingNumbers.length > 0 && (
                  <div className="rounded-lg border border-dashed border-line bg-subtle/40 px-3 py-2 text-[11px] text-content-secondary">
                    Missing semester(s): {missingNumbers.join(', ')}
                  </div>
                )}

                {isDraft && curriculum.semesters.length < curriculum.durationSemesters && (
                  <Button
                    type="button"
                    size="sm"
                    variant="secondary"
                    className="w-full"
                    disabled={mutating}
                    onClick={() => {
                      setEditingSem(null);
                      setSemModalOpen(true);
                    }}
                  >
                    <Plus className="h-3.5 w-3.5 mr-1.5" />
                    Add Semester
                  </Button>
                )}
              </div>
            </Card>
          </div>

          {/* Center Panel: Semester Academic Configuration */}
          <div className="xl:col-span-6 space-y-6">
            {!activeSemester ? (
              <Card>
                <EmptyState
                  title="No semester selected"
                  description="Add a semester to begin assigning subjects, labs, credits, and elective groups."
                  action={
                    isDraft ? (
                      <Button
                        type="button"
                        disabled={mutating}
                        onClick={() => {
                          setEditingSem(null);
                          setSemModalOpen(true);
                        }}
                      >
                        Add Semester
                      </Button>
                    ) : undefined
                  }
                />
              </Card>
            ) : (
              <>
                <Card>
                  <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 mb-4">
                    <h3 className="text-lg font-semibold text-content-primary">
                      Semester {activeSemester.semesterNumber} — {activeSemester.name}
                    </h3>
                    {isDraft && (
                      <div className="flex flex-wrap gap-2">
                        <Button
                          type="button"
                          size="sm"
                          disabled={mutating}
                          onClick={() => {
                            setEditingAssignment(null);
                            setAssignInitialUnit('THEORY');
                            setAssignModalOpen(true);
                          }}
                        >
                          <Plus className="h-3.5 w-3.5 mr-1" />
                          Add Subject
                        </Button>
                        <Button
                          type="button"
                          size="sm"
                          variant="secondary"
                          disabled={mutating}
                          onClick={() => {
                            setEditingAssignment(null);
                            setAssignInitialUnit('LAB');
                            setAssignModalOpen(true);
                          }}
                        >
                          <FlaskConical className="h-3.5 w-3.5 mr-1" />
                          Add Lab
                        </Button>
                        <Button
                          type="button"
                          size="sm"
                          variant="secondary"
                          disabled={mutating}
                          onClick={() => {
                            setEditingGroup(null);
                            setGroupModalOpen(true);
                          }}
                        >
                          <Layers className="h-3.5 w-3.5 mr-1" />
                          Add Elective Group
                        </Button>
                      </div>
                    )}
                  </div>
                  <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 mb-5">
                    <div className="rounded-lg border border-line bg-subtle/40 p-3">
                      <div className="text-xs text-content-secondary">Required Credits</div>
                      <div className="text-lg font-bold text-content-primary">
                        {(activeSemester.creditSummary?.totalRequiredCredits ?? 0).toFixed(2)}
                      </div>
                    </div>
                    <div className="rounded-lg border border-line bg-subtle/40 p-3">
                      <div className="text-xs text-content-secondary">Available Elective Credits</div>
                      <div className="text-lg font-bold text-emerald-600 dark:text-emerald-400">
                        {(activeSemester.creditSummary?.availableElectiveCredits ?? 0).toFixed(2)}
                      </div>
                    </div>
                    <div className="rounded-lg border border-line bg-subtle/40 p-3">
                      <div className="text-xs text-content-secondary">Required Elective Credits</div>
                      <div className="text-lg font-bold text-primary">
                        {(activeSemester.creditSummary?.requiredElectiveCredits ?? 0).toFixed(2)}
                      </div>
                    </div>
                  </div>

                  <h3 className="text-xs font-semibold uppercase tracking-wide text-content-secondary mb-2">
                    Core & Non-Credit Assignments
                  </h3>
                  {nonElectiveAssignments.length === 0 ? (
                    <p className="text-xs text-content-secondary py-3">
                      No core or non-credit assignments in this semester yet.
                    </p>
                  ) : (
                    <div className="overflow-x-auto">
                      <table className="w-full text-left text-xs">
                        <thead className="border-b border-line text-content-secondary uppercase">
                          <tr>
                            <th className="py-2 pr-3">Subject</th>
                            <th className="py-2 pr-3">Paper Code</th>
                            <th className="py-2 pr-3">Type</th>
                            <th className="py-2 pr-3">Requirement</th>
                            <th className="py-2 pr-3">Credits</th>
                            <th className="py-2 pr-3">Marks</th>
                            {isDraft && <th className="py-2 text-right">Actions</th>}
                          </tr>
                        </thead>
                        <tbody className="divide-y divide-line">
                          {nonElectiveAssignments.map((item) => {
                            const isOfficial = item.sourceCentralCsId != null;
                            return (
                              <tr key={item.id}>
                                <td className="py-2.5 pr-3">
                                  <div className="font-medium text-content-primary">
                                    {item.effectiveName || item.snapshotSubjectName}
                                  </div>
                                  {item.assignmentName && item.assignmentName !== item.snapshotSubjectName && (
                                    <div className="text-[11px] text-content-secondary">
                                      Catalog: {item.snapshotSubjectName}
                                    </div>
                                  )}
                                  <div className="mt-1 flex flex-wrap items-center gap-1">
                                    {isOfficial ? (
                                      item.officialSubjectCode &&
                                      (item.snapshotSubjectCode !== item.officialSubjectCode ||
                                        item.snapshotSubjectName !== item.officialSubjectName) ? (
                                        <StatusBadge label="Replaced (Template Slot)" variant="warning" />
                                      ) : (
                                        <StatusBadge label="From Template" variant="info" />
                                      )
                                    ) : isAdoptedCurriculum ? (
                                      <StatusBadge label="Local Custom" variant="neutral" />
                                    ) : null}
                                  </div>
                                  {item.officialSubjectCode && (
                                    <div className="mt-0.5 text-[11px] text-content-secondary">
                                      Official: {item.officialSubjectCode} — {item.officialSubjectName}
                                    </div>
                                  )}
                                </td>
                                <td className="py-2.5 pr-3 font-mono text-content-secondary">
                                  {item.effectiveCode}
                                </td>
                                <td className="py-2.5 pr-3">
                                  <StatusBadge label={item.unitType} variant="info" />
                                </td>
                                <td className="py-2.5 pr-3">
                                  <StatusBadge label={item.requirementType} variant="neutral" />
                                </td>
                                <td className="py-2.5 pr-3">
                                  <div className="font-semibold">{item.credits.toFixed(2)}</div>
                                  {item.officialCredits != null && (
                                    <div className="text-[11px] text-content-secondary">
                                      Official: {Number(item.officialCredits).toFixed(2)}
                                    </div>
                                  )}
                                </td>
                                <td className="py-2.5 pr-3 text-content-secondary">
                                  <div>
                                    {item.maxMarks !== null
                                      ? `${item.passingMarks ?? '—'} / ${item.maxMarks}`
                                      : '—'}
                                  </div>
                                  {item.officialMaxMarks != null && (
                                    <div className="text-[11px]">
                                      Official: {item.officialPassingMarks ?? '—'} /{' '}
                                      {item.officialMaxMarks}
                                    </div>
                                  )}
                                </td>
                                {isDraft && (
                                  <td className="py-2.5 text-right whitespace-nowrap space-x-1.5">
                                    <Button
                                      type="button"
                                      size="sm"
                                      variant="secondary"
                                      disabled={mutating}
                                      onClick={() => {
                                        setEditingAssignment(item);
                                        setAssignInitialUnit(item.unitType);
                                        setAssignModalOpen(true);
                                      }}
                                    >
                                      Edit
                                    </Button>
                                    <Button
                                      type="button"
                                      size="sm"
                                      variant="danger"
                                      disabled={mutating}
                                      onClick={() => setRemovingAssignment(item)}
                                    >
                                      Remove
                                    </Button>
                                  </td>
                                )}
                              </tr>
                            );
                          })}
                        </tbody>
                      </table>
                    </div>
                  )}
                </Card>

                {/* Expandable Elective Group Sections */}
                {activeSemester.electiveGroups.map((group) => {
                  const isOpen = expandedGroups[group.id] ?? true;
                  const groupSubjects = activeSemester.subjects.filter(
                    (s) => s.electiveGroupId === group.id
                  );
                  return (
                    <Card key={group.id}>
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <button
                          type="button"
                          onClick={() => toggleGroup(group.id)}
                          className="flex items-center gap-2 text-left"
                        >
                          {isOpen ? (
                            <ChevronDown className="h-4 w-4 text-content-secondary" />
                          ) : (
                            <ChevronRight className="h-4 w-4 text-content-secondary" />
                          )}
                          <div>
                            <div className="text-sm font-semibold text-content-primary">
                              {group.name} ({group.code})
                            </div>
                            <div className="text-xs text-content-secondary">
                              Choose {group.minSelectCount === group.maxSelectCount
                                ? group.minSelectCount
                                : `${group.minSelectCount}–${group.maxSelectCount}`}
                              , Required Credits: {group.requiredCredits.toFixed(2)} •{' '}
                              {groupSubjects.length} option(s)
                            </div>
                          </div>
                        </button>
                        {isDraft && (
                          <div className="flex items-center gap-1.5">
                            <Button
                              type="button"
                              size="sm"
                              variant="secondary"
                              disabled={mutating}
                              onClick={() => {
                                setEditingGroup(group);
                                setGroupModalOpen(true);
                              }}
                            >
                              Edit Group
                            </Button>
                            <Button
                              type="button"
                              size="sm"
                              variant="danger"
                              disabled={mutating}
                              onClick={() => setDeletingGroup(group)}
                            >
                              Delete
                            </Button>
                          </div>
                        )}
                      </div>

                      {isOpen && (
                        <div className="mt-4 overflow-x-auto">
                          {groupSubjects.length === 0 ? (
                            <p className="text-xs text-content-secondary">
                              No elective subjects assigned to this group yet.
                            </p>
                          ) : (
                            <table className="w-full text-left text-xs">
                              <thead className="border-b border-line text-content-secondary uppercase">
                                <tr>
                                  <th className="py-2 pr-3">Subject</th>
                                  <th className="py-2 pr-3">Paper Code</th>
                                  <th className="py-2 pr-3">Type</th>
                                  <th className="py-2 pr-3">Credits</th>
                                  <th className="py-2 pr-3">Marks</th>
                                  {isDraft && <th className="py-2 text-right">Actions</th>}
                                </tr>
                              </thead>
                              <tbody className="divide-y divide-line">
                                {groupSubjects.map((item) => {
                                  return (
                                    <tr key={item.id}>
                                      <td className="py-2 pr-3 font-medium text-content-primary">
                                        <div>{item.effectiveName || item.snapshotSubjectName}</div>
                                        {item.assignmentName && item.assignmentName !== item.snapshotSubjectName && (
                                          <div className="text-[11px] font-normal text-content-secondary">
                                            Catalog: {item.snapshotSubjectName}
                                          </div>
                                        )}
                                      </td>
                                      <td className="py-2 pr-3 font-mono text-content-secondary">
                                        {item.effectiveCode}
                                      </td>
                                      <td className="py-2 pr-3">
                                        <StatusBadge label={item.unitType} variant="info" />
                                      </td>
                                      <td className="py-2 pr-3 font-semibold">
                                        {item.credits.toFixed(2)}
                                      </td>
                                      <td className="py-2 pr-3 text-content-secondary">
                                        {item.maxMarks !== null
                                          ? `${item.passingMarks ?? '—'} / ${item.maxMarks}`
                                          : '—'}
                                      </td>
                                      {isDraft && (
                                        <td className="py-2 text-right whitespace-nowrap space-x-1.5">
                                          <Button
                                            type="button"
                                            size="sm"
                                            variant="secondary"
                                            disabled={mutating}
                                            onClick={() => {
                                              setEditingAssignment(item);
                                              setAssignInitialUnit(item.unitType);
                                              setAssignModalOpen(true);
                                            }}
                                          >
                                            Edit
                                          </Button>
                                          <Button
                                            type="button"
                                            size="sm"
                                            variant="danger"
                                            disabled={mutating}
                                            onClick={() => setRemovingAssignment(item)}
                                          >
                                            Remove
                                          </Button>
                                        </td>
                                      )}
                                    </tr>
                                  );
                                })}
                              </tbody>
                            </table>
                          )}
                        </div>
                      )}
                    </Card>
                  );
                })}
              </>
            )}
          </div>

          {/* Right Panel: Readiness & Summary */}
          <div className="xl:col-span-3">
            <CurriculumReadinessPanel curriculum={curriculum} />
          </div>
        </div>
      </div>

      {/* Modals */}
      <CurriculumFormModal
        isOpen={editDraftOpen}
        onClose={() => setEditDraftOpen(false)}
        mode="edit"
        initialData={curriculum}
        onSubmitUpdate={async (values, capturedVersion) => {
          await ops.updateDraftCurriculum.mutateAsync({
            id: curriculum.id,
            payload: { ...values, expectedCurriculumVersion: capturedVersion },
          });
          setBannerMsg('Draft metadata updated.');
        }}
        onRefreshAuthoritative={refetch}
        isPending={ops.updateDraftCurriculum.isPending || mutating}
      />

      <CloneCurriculumModal
        isOpen={cloneOpen}
        onClose={() => setCloneOpen(false)}
        source={curriculum}
        onSubmitClone={async (versionLabel, capturedSourceVersion) => {
          const cloned = await ops.cloneCurriculum.mutateAsync({
            id: curriculum.id,
            payload: { versionLabel, expectedSourceVersion: capturedSourceVersion },
          });
          navigate(`/college/academic/courses/${curriculum.courseId}/curricula/${cloned.id}`);
        }}
        onRefreshAuthoritative={refetch}
        isPending={ops.cloneCurriculum.isPending || mutating}
      />

      <PublishCurriculumReviewModal
        isOpen={publishOpen}
        onClose={() => setPublishOpen(false)}
        curriculum={curriculum}
        onConfirmPublish={async (capturedVersion) => {
          await ops.publishCurriculum.mutateAsync({
            id: curriculum.id,
            payload: { expectedCurriculumVersion: capturedVersion },
          });
          setBannerMsg('Curriculum published and locked.');
        }}
        onRefreshAuthoritative={refetch}
        isPending={ops.publishCurriculum.isPending || mutating}
      />

      <AcademicConfirmModal
        isOpen={refreshOpen}
        onClose={() => setRefreshOpen(false)}
        title="Refresh Draft Snapshots"
        description="Updates this draft's course and subject identity snapshots from the current catalog. Preserves curriculum duration, credits, and marks."
        confirmLabel="Refresh Snapshots"
        capturedVersion={curriculum.version}
        latestVersion={curriculum.version}
        onConfirm={async (capturedVersion) => {
          await ops.refreshSnapshots.mutateAsync({
            id: curriculum.id,
            payload: { expectedCurriculumVersion: capturedVersion },
          });
          setBannerMsg('Snapshot refresh completed.');
        }}
        onRefreshAuthoritative={refetch}
        isPending={ops.refreshSnapshots.isPending || mutating}
      />

      <AcademicConfirmModal
        isOpen={reopenOpen}
        onClose={() => setReopenOpen(false)}
        title="Reopen Curriculum as Draft"
        description="Moves this unused published curriculum back to DRAFT so you can edit semesters, subjects, and credits."
        confirmLabel="Reopen as Draft"
        capturedVersion={curriculum.version}
        latestVersion={curriculum.version}
        onConfirm={async (capturedVersion) => {
          await ops.reopenCurriculum.mutateAsync({
            id: curriculum.id,
            payload: { expectedCurriculumVersion: capturedVersion },
          });
          setBannerMsg('Curriculum reopened as draft.');
        }}
        onRefreshAuthoritative={refetch}
        isPending={ops.reopenCurriculum.isPending || mutating}
      />

      <AcademicConfirmModal
        isOpen={archiveOpen}
        onClose={() => setArchiveOpen(false)}
        title="Archive Curriculum"
        description="Archived curricula remain historically readable but cannot be used for new enrollments."
        confirmLabel="Archive Curriculum"
        capturedVersion={curriculum.version}
        latestVersion={curriculum.version}
        onConfirm={async (capturedVersion) => {
          await ops.archiveCurriculum.mutateAsync({
            id: curriculum.id,
            payload: { expectedCurriculumVersion: capturedVersion },
          });
          setBannerMsg('Curriculum archived.');
        }}
        onRefreshAuthoritative={refetch}
        isPending={ops.archiveCurriculum.isPending || mutating}
      />

      <AcademicConfirmModal
        isOpen={deleteDraftOpen}
        onClose={() => setDeleteDraftOpen(false)}
        title="Delete Draft Curriculum"
        description="Permanently removes this draft curriculum and all of its semesters, elective groups, and assignments."
        confirmLabel="Delete Draft"
        confirmVariant="danger"
        capturedVersion={curriculum.version}
        latestVersion={curriculum.version}
        onConfirm={async (capturedVersion) => {
          await ops.deleteDraftCurriculum.mutateAsync({
            id: curriculum.id,
            courseId: curriculum.courseId,
            expectedCurriculumVersion: capturedVersion,
          });
          navigate(`/college/academic/courses/${curriculum.courseId}`);
        }}
        onRefreshAuthoritative={refetch}
        isPending={ops.deleteDraftCurriculum.isPending || mutating}
      />

      <SemesterFormModal
        isOpen={semModalOpen}
        onClose={() => setSemModalOpen(false)}
        curriculumDuration={curriculum.durationSemesters}
        curriculumVersion={curriculum.version}
        suggestedNumber={nextSuggestedSemNumber}
        semester={currentEditingSem}
        onSubmitCreate={async (values, capturedCurrVer) => {
          const res = await ops.createSemester.mutateAsync({
            id: curriculum.id,
            payload: { ...values, expectedCurriculumVersion: capturedCurrVer },
          });
          setSelectedSemId(res.data.id);
          setBannerMsg(`Semester ${values.semesterNumber} added.`);
        }}
        onSubmitUpdate={async (values, capturedCurrVer, capturedSemVer) => {
          if (!editingSem) return;
          await ops.updateSemester.mutateAsync({
            id: curriculum.id,
            semesterId: editingSem.id,
            payload: {
              ...values,
              expectedCurriculumVersion: capturedCurrVer,
              expectedVersion: capturedSemVer,
            },
          });
          setBannerMsg(`Semester ${values.semesterNumber} updated.`);
        }}
        onRefreshAuthoritative={refetch}
        isPending={ops.createSemester.isPending || ops.updateSemester.isPending || mutating}
      />

      {deletingSem && (
        <AcademicConfirmModal
          isOpen={Boolean(deletingSem)}
          onClose={() => setDeletingSem(null)}
          title={`Delete Semester ${deletingSem.semesterNumber}`}
          description="Deletion succeeds only if this semester has no elective groups or subject assignments."
          confirmLabel="Delete Semester"
          confirmVariant="danger"
          capturedVersion={curriculum.version}
          latestVersion={curriculum.version}
          onConfirm={async (capturedCurrVer) => {
            await ops.deleteSemester.mutateAsync({
              id: curriculum.id,
              semesterId: deletingSem.id,
              expectedCurriculumVersion: capturedCurrVer,
              expectedVersion: deletingSem.version,
            });
            setBannerMsg(`Semester ${deletingSem.semesterNumber} deleted.`);
          }}
          onRefreshAuthoritative={refetch}
          isPending={ops.deleteSemester.isPending || mutating}
        />
      )}

      {activeSemester && (
        <>
          <CurriculumSubjectAssignmentModal
            isOpen={assignModalOpen}
            onClose={() => setAssignModalOpen(false)}
            courseDegreeType={curriculum.snapshotDegreeType}
            semesterNumber={activeSemester.semesterNumber}
            curriculumVersion={curriculum.version}
            electiveGroups={activeSemester.electiveGroups}
            suggestedDisplayOrder={activeSemester.subjects.length + 1}
            initialUnitType={assignInitialUnit}
            assignment={currentEditingAssignment}
            onSubmitCreate={async (values, capturedCurrVer) => {
              await ops.assignSubject.mutateAsync({
                id: curriculum.id,
                semesterId: activeSemester.id,
                payload: {
                  subjectId: values.subjectId,
                  assignmentCode: values.assignmentCode,
                  assignmentName: values.assignmentName,
                  unitType: values.unitType,
                  requirementType: values.requirementType,
                  electiveGroupId: values.electiveGroupId,
                  credits: values.credits,
                  maxMarks: values.maxMarks,
                  passingMarks: values.passingMarks,
                  displayOrder: values.displayOrder,
                  expectedCurriculumVersion: capturedCurrVer,
                },
              });
              setBannerMsg('Assignment added to semester.');
            }}
            onSubmitInlineCreate={async (values, capturedCurrVer) => {
              await ops.createAndAssignSubject.mutateAsync({
                id: curriculum.id,
                semesterId: activeSemester.id,
                payload: {
                  subjectCode: values.inlineSubjectCode,
                  subjectName: values.inlineSubjectName,
                  defaultUnitType: values.inlineDefaultUnitType,
                  assignmentCode: values.assignmentCode,
                  assignmentName: values.assignmentName,
                  unitType: values.unitType,
                  requirementType: values.requirementType,
                  electiveGroupId: values.electiveGroupId,
                  credits: values.credits,
                  maxMarks: values.maxMarks,
                  passingMarks: values.passingMarks,
                  displayOrder: values.displayOrder,
                  expectedCurriculumVersion: capturedCurrVer,
                },
              });
              setBannerMsg('Local subject created and assigned to semester.');
            }}
            onSubmitInlineReplace={async (values, capturedCurrVer, capturedAssignVer) => {
              if (!editingAssignment) return;
              await ops.replaceAssignmentWithNewSubject.mutateAsync({
                id: curriculum.id,
                semesterId: activeSemester.id,
                assignmentId: editingAssignment.id,
                payload: {
                  subjectCode: values.inlineSubjectCode,
                  subjectName: values.inlineSubjectName,
                  defaultUnitType: values.inlineDefaultUnitType,
                  assignmentCode: values.assignmentCode,
                  assignmentName: values.assignmentName,
                  unitType: values.unitType,
                  requirementType: values.requirementType,
                  electiveGroupId: values.electiveGroupId,
                  credits: values.credits,
                  maxMarks: values.maxMarks,
                  passingMarks: values.passingMarks,
                  displayOrder: values.displayOrder,
                  expectedCurriculumVersion: capturedCurrVer,
                  expectedVersion: capturedAssignVer,
                },
              });
              setBannerMsg('Local subject created and assignment updated.');
            }}
            onSubmitUpdate={async (values, capturedCurrVer, capturedAssignVer) => {
              if (!editingAssignment) return;
              await ops.updateAssignment.mutateAsync({
                id: curriculum.id,
                semesterId: activeSemester.id,
                assignmentId: editingAssignment.id,
                payload: {
                  replacementSubjectId:
                    values.subjectId && values.subjectId !== editingAssignment.subjectId
                      ? values.subjectId
                      : null,
                  assignmentCode: values.assignmentCode,
                  assignmentName: values.assignmentName,
                  unitType: values.unitType,
                  requirementType: values.requirementType,
                  electiveGroupId: values.electiveGroupId,
                  credits: values.credits,
                  maxMarks: values.maxMarks,
                  passingMarks: values.passingMarks,
                  displayOrder: values.displayOrder,
                  expectedCurriculumVersion: capturedCurrVer,
                  expectedVersion: capturedAssignVer,
                },
              });
              setBannerMsg('Assignment updated.');
            }}
            onRefreshAuthoritative={refetch}
            isPending={ops.assignSubject.isPending || ops.updateAssignment.isPending || mutating}
          />

          {removingAssignment && (
            <AcademicConfirmModal
              isOpen={Boolean(removingAssignment)}
              onClose={() => setRemovingAssignment(null)}
              title={`Remove ${removingAssignment.snapshotSubjectName}`}
              description="Removes this assignment from the draft semester."
              confirmLabel="Remove Assignment"
              confirmVariant="danger"
              capturedVersion={curriculum.version}
              latestVersion={curriculum.version}
              onConfirm={async (capturedCurrVer) => {
                await ops.removeAssignment.mutateAsync({
                  id: curriculum.id,
                  semesterId: activeSemester.id,
                  assignmentId: removingAssignment.id,
                  expectedCurriculumVersion: capturedCurrVer,
                  expectedVersion: removingAssignment.version,
                });
                setBannerMsg('Assignment removed.');
              }}
              onRefreshAuthoritative={refetch}
              isPending={ops.removeAssignment.isPending || mutating}
            />
          )}

          <ElectiveGroupFormModal
            isOpen={groupModalOpen}
            onClose={() => setGroupModalOpen(false)}
            semesterNumber={activeSemester.semesterNumber}
            curriculumVersion={curriculum.version}
            group={currentEditingGroup}
            onSubmitCreate={async (values, capturedCurrVer) => {
              await ops.createElectiveGroup.mutateAsync({
                id: curriculum.id,
                semesterId: activeSemester.id,
                payload: { ...values, expectedCurriculumVersion: capturedCurrVer },
              });
              setBannerMsg(`Elective group ${values.code} created.`);
            }}
            onSubmitUpdate={async (values, capturedCurrVer, capturedGroupVer) => {
              if (!editingGroup) return;
              await ops.updateElectiveGroup.mutateAsync({
                id: curriculum.id,
                semesterId: activeSemester.id,
                groupId: editingGroup.id,
                payload: {
                  ...values,
                  expectedCurriculumVersion: capturedCurrVer,
                  expectedVersion: capturedGroupVer,
                },
              });
              setBannerMsg(`Elective group ${values.code} updated.`);
            }}
            onRefreshAuthoritative={refetch}
            isPending={ops.createElectiveGroup.isPending || ops.updateElectiveGroup.isPending || mutating}
          />

          {deletingGroup && (
            <AcademicConfirmModal
              isOpen={Boolean(deletingGroup)}
              onClose={() => setDeletingGroup(null)}
              title={`Delete Elective Group ${deletingGroup.code}`}
              description="Deletion succeeds only if no subject assignments belong to this elective group."
              confirmLabel="Delete Group"
              confirmVariant="danger"
              capturedVersion={curriculum.version}
              latestVersion={curriculum.version}
              onConfirm={async (capturedCurrVer) => {
                await ops.deleteElectiveGroup.mutateAsync({
                  id: curriculum.id,
                  semesterId: activeSemester.id,
                  groupId: deletingGroup.id,
                  expectedCurriculumVersion: capturedCurrVer,
                  expectedVersion: deletingGroup.version,
                });
                setBannerMsg(`Elective group ${deletingGroup.code} deleted.`);
              }}
              onRefreshAuthoritative={refetch}
              isPending={ops.deleteElectiveGroup.isPending || mutating}
            />
          )}
        </>
      )}
    </PageContainer>
  );
};
