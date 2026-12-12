import { requireSavedResponse, useFormFeedback } from '@/hooks/useFormFeedback';
import React, { useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  AlertTriangle,
  Archive,
  ArrowLeft,
  BookOpen,
  CheckCircle2,
  ChevronRight,
  Copy,
  Edit,
  ExternalLink,
  Home,
  Lock,
  Plus,
  Search,
  Send,
  ShieldCheck,
  Trash2,
} from 'lucide-react';
import { clsx } from 'clsx';
import { PageContainer } from '@/components/layout/PageContainer';
import { EmptyState, StatusBadge } from '@/components/dashboard';
import { Alert, Button, Card, ErrorState, Input, LoadingSpinner, Modal, Select } from '@/components/ui';
import { CentralConfirmModal } from '@/components/central-academic/CentralConfirmModal';
import {
  CURRICULUM_STATUS_LABELS,
  getCentralAcademicErrorMessage,
  REQUIREMENT_TYPE_LABELS,
  UNIT_TYPE_LABELS,
  VERIFICATION_STATUS_LABELS,
} from '@/components/central-academic/centralAcademicLabels';
import {
  isStaleCentralVersionConflict,
  useAddCentralElectiveGroup,
  useAddCentralSemester,
  useArchiveCentralCurriculum,
  useAssignCentralSubject,
  useCentralCurriculumDetail,
  useCentralSubjects,
  useCloneCentralCurriculum,
  useDeleteCentralElectiveGroup,
  useIsCentralCurriculumMutating,
  useMarkCentralCurriculumAsDefault,
  usePublishCentralCurriculum,
  useRemoveCentralAssignment,
  useUpdateCentralAssignment,
  useUpdateCentralElectiveGroup,
  useVerifyCentralCurriculum,
} from '@/hooks/useCentralAcademic';
import type { AcademicUnitType, CurriculumRequirementType } from '@/types/academic';
import type {
  CentralCurriculumSubjectResponse,
  CentralElectiveGroupResponse,
  CentralSubjectResponse,
} from '@/types/centralAcademic';

export const CentralCurriculumBuilderPage: React.FC = () => {
  const { curriculumId } = useParams<{ curriculumId: string }>();
  const navigate = useNavigate();
  const numericId = Number(curriculumId);
  const isValidId = Number.isInteger(numericId) && numericId > 0;

  const { data: curriculum, isLoading, isError, error, refetch } = useCentralCurriculumDetail(
    numericId,
    isValidId
  );
  const { data: subjectsPage } = useCentralSubjects(
    { status: 'ACTIVE', page: 0, size: 200 },
    Boolean(curriculum)
  );

  const isMutating = useIsCentralCurriculumMutating(numericId);
  const addSemester = useAddCentralSemester(numericId);
  const addElectiveGroup = useAddCentralElectiveGroup(numericId);
  const updateElectiveGroup = useUpdateCentralElectiveGroup(numericId);
  const deleteElectiveGroup = useDeleteCentralElectiveGroup(numericId);
  const assignSubject = useAssignCentralSubject(numericId);
  const updateAssignment = useUpdateCentralAssignment(numericId);
  const removeAssignment = useRemoveCentralAssignment(numericId);
  const verifyCurriculum = useVerifyCentralCurriculum(numericId);
  const markAsDefault = useMarkCentralCurriculumAsDefault(numericId);
  const publishCurriculum = usePublishCentralCurriculum(numericId);
  const archiveCurriculum = useArchiveCentralCurriculum(numericId);
  const cloneCurriculum = useCloneCentralCurriculum(curriculum?.centralCourseId ?? 0);

  const [selectedSemesterId, setSelectedSemesterId] = useState<number | null>(null);
  const [subjectSearch, setSubjectSearch] = useState('');
  const [unitFilter, setUnitFilter] = useState<'' | AcademicUnitType>('');
  const [feedback, setFeedback] = useState<{ type: 'success' | 'error'; message: string } | null>(
    null
  );
  const [staleConflictDetected, setStaleConflictDetected] = useState(false);

  const handleMutationError = (err: unknown) => {
    if (isStaleCentralVersionConflict(err)) {
      setStaleConflictDetected(true);
    }
    setFeedback({ type: 'error', message: getCentralAcademicErrorMessage(err) });
  };

  // Add Semester Modal State
  const [isSemModalOpen, setIsSemModalOpen] = useState(false);
  const [semNumber, setSemNumber] = useState('1');
  const [semName, setSemName] = useState('Semester 1');

  // Add / Edit Elective Group Modal State
  const [isGroupModalOpen, setIsGroupModalOpen] = useState(false);
  const [editingGroup, setEditingGroup] = useState<CentralElectiveGroupResponse | null>(null);
  const [egCode, setEgCode] = useState('');
  const [egName, setEgName] = useState('');
  const [egMin, setEgMin] = useState('1');
  const [egMax, setEgMax] = useState('1');
  const [egCredits, setEgCredits] = useState('3.00');

  // Assign / Edit Subject Modal State
  const [assigningSubject, setAssigningSubject] = useState<CentralSubjectResponse | null>(null);
  const [editingAssignment, setEditingAssignment] =
    useState<CentralCurriculumSubjectResponse | null>(null);
  const [assignCode, setAssignCode] = useState('');
  const [assignUnitType, setAssignUnitType] = useState<AcademicUnitType>('THEORY');
  const [assignReqType, setAssignReqType] = useState<CurriculumRequirementType>('CORE');
  const [assignGroupId, setAssignGroupId] = useState<string>('');
  const [assignMandatory, setAssignMandatory] = useState(true);
  const [assignCredits, setAssignCredits] = useState('4.00');
  const [assignMaxMarks, setAssignMaxMarks] = useState('100.00');
  const [assignPassingMarks, setAssignPassingMarks] = useState('40.00');
  const [assignDisplayOrder, setAssignDisplayOrder] = useState('1');

  // Clone Modal State
  const [isCloneModalOpen, setIsCloneModalOpen] = useState(false);
  const [cloneLabel, setCloneLabel] = useState('');

  // Lifecycle Confirm State
  const [confirmAction, setConfirmAction] = useState<
    'verify' | 'markDefault' | 'publish' | 'archive' | null
  >(null);

  const semesters = curriculum?.semesters ?? [];
  const activeSemester = useMemo(() => {
    if (semesters.length === 0) return null;
    return semesters.find((s) => s.id === selectedSemesterId) ?? semesters[0];
  }, [semesters, selectedSemesterId]);

  const filteredBankSubjects = useMemo(() => {
    const list = subjectsPage?.content ?? [];
    return list.filter((s) => {
      if (unitFilter && s.defaultUnitType !== unitFilter) return false;
      if (subjectSearch.trim()) {
        const q = subjectSearch.trim().toLowerCase();
        return (
          s.officialCode.toLowerCase().includes(q) ||
          s.officialName.toLowerCase().includes(q) ||
          s.contextKey.toLowerCase().includes(q)
        );
      }
      return true;
    });
  }, [subjectsPage?.content, unitFilter, subjectSearch]);

  // Required academic credit totals (CORE + Elective Group requiredCredits, never summing every option)
  const summaryStats = useMemo(() => {
    let totalAssignments = 0;
    let totalRequiredCredits = 0;
    let emptySemesters = 0;
    for (const sem of semesters) {
      totalAssignments += sem.subjects.length;
      if (sem.subjects.length === 0) emptySemesters += 1;
      for (const s of sem.subjects) {
        if (s.requirementType === 'CORE') {
          totalRequiredCredits += Number(s.credits || 0);
        }
      }
      for (const eg of sem.electiveGroups) {
        totalRequiredCredits += Number(eg.requiredCredits || 0);
      }
    }
    return {
      totalAssignments,
      totalRequiredCredits,
      emptySemesters,
      configuredSemesters: semesters.length,
    };
  }, [semesters]);

  if (!isValidId) {
    return (
      <PageContainer maxWidth="7xl">
        <ErrorState title="Invalid Curriculum ID" message="The curriculum ID is invalid." />
      </PageContainer>
    );
  }

  const formSubmission = useFormFeedback(
    isSemModalOpen || isGroupModalOpen || Boolean(assigningSubject) || Boolean(editingAssignment)
  );

  if (isLoading) {
    return (
      <PageContainer maxWidth="7xl">
        <div className="py-16 flex flex-col items-center justify-center rounded-2xl border border-line bg-surface">
          <LoadingSpinner size="lg" />
          <p className="mt-3 text-sm text-content-secondary">Loading Central Curriculum Builder...</p>
        </div>
      </PageContainer>
    );
  }

  if (isError || !curriculum) {
    return (
      <PageContainer maxWidth="7xl">
        <ErrorState
          title="Failed to load central curriculum"
          message={getCentralAcademicErrorMessage(error)}
          onRetry={() => refetch()}
        />
      </PageContainer>
    );
  }

  const isDraft = curriculum.status === 'DRAFT';

  const handleOpenAddSemester = () => {
    const nextNum = semesters.length + 1;
    setSemNumber(String(Math.min(nextNum, curriculum.durationSemesters)));
    setSemName(`Semester ${Math.min(nextNum, curriculum.durationSemesters)}`);
    setIsSemModalOpen(true);
  };

  const handleAddSemesterSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    if (!formSubmission.begin()) return;
    try {
      const updated = requireSavedResponse(await addSemester.mutateAsync({
        semesterNumber: Number(semNumber),
        name: semName.trim(),
        expectedCurriculumVersion: curriculum.version,
      }));
      await formSubmission.saved('Central semester created successfully');
      setIsSemModalOpen(false);
      const createdSem = updated.semesters.find((s) => s.semesterNumber === Number(semNumber));
      if (createdSem) setSelectedSemesterId(createdSem.id);
    } catch (err) {
      if (await formSubmission.failed(err, 'Unable to save central curriculum changes')) handleMutationError(err);
    } finally {
      formSubmission.end();
    }
  };

  const handleSaveElectiveGroupSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeSemester) return;
    setFeedback(null);
    if (!formSubmission.begin()) return;
    try {
      const basePayload = {
        code: egCode.trim().toUpperCase(),
        name: egName.trim(),
        minSelectCount: Number(egMin),
        maxSelectCount: Number(egMax),
        requiredCredits: Number(egCredits),
        expectedCurriculumVersion: curriculum.version,
      };
      if (editingGroup) {
        requireSavedResponse(await updateElectiveGroup.mutateAsync({
          semesterId: activeSemester.id,
          groupId: editingGroup.id,
          payload: basePayload,
        }));
      } else {
        requireSavedResponse(await addElectiveGroup.mutateAsync({
          semesterId: activeSemester.id,
          payload: basePayload,
        }));
      }
      await formSubmission.saved(editingGroup ? 'Central elective group updated successfully' : 'Central elective group created successfully');
      setIsGroupModalOpen(false);
      setEditingGroup(null);
      setEgCode('');
      setEgName('');
    } catch (err) {
      if (await formSubmission.failed(err, 'Unable to save central curriculum changes')) handleMutationError(err);
    } finally {
      formSubmission.end();
    }
  };

  const handleOpenEditGroup = (eg: CentralElectiveGroupResponse) => {
    setEditingGroup(eg);
    setEgCode(eg.code);
    setEgName(eg.name);
    setEgMin(String(eg.minSelectCount));
    setEgMax(String(eg.maxSelectCount));
    setEgCredits(String(eg.requiredCredits));
    setIsGroupModalOpen(true);
  };

  const handleDeleteGroup = async (eg: CentralElectiveGroupResponse) => {
    if (!activeSemester) return;
    setFeedback(null);
    try {
      await deleteElectiveGroup.mutateAsync({
        semesterId: activeSemester.id,
        groupId: eg.id,
        expectedCurriculumVersion: curriculum.version,
      });
      setFeedback({ type: 'success', message: `Deleted elective group ${eg.code}.` });
    } catch (err) {
      handleMutationError(err);
    }
  };

  const handleOpenAssignModal = (subject: CentralSubjectResponse) => {
    if (!activeSemester) {
      setFeedback({ type: 'error', message: 'Add a semester first before assigning subjects.' });
      return;
    }
    setEditingAssignment(null);
    setAssigningSubject(subject);
    setAssignCode('');
    setAssignUnitType(subject.defaultUnitType);
    setAssignReqType('CORE');
    setAssignGroupId('');
    setAssignMandatory(true);
    setAssignCredits(subject.defaultUnitType === 'LAB' ? '2.00' : '4.00');
    setAssignMaxMarks(subject.defaultUnitType === 'LAB' ? '50.00' : '100.00');
    setAssignPassingMarks(subject.defaultUnitType === 'LAB' ? '20.00' : '40.00');
    setAssignDisplayOrder(String(activeSemester.subjects.length + 1));
  };

  const handleOpenEditAssignment = (item: CentralCurriculumSubjectResponse) => {
    setAssigningSubject(null);
    setEditingAssignment(item);
    setAssignCode(item.officialAssignmentCode ?? '');
    setAssignUnitType(item.unitType);
    setAssignReqType(item.requirementType);
    // Find matching elective group by checking which group exists in activeSemester if ELECTIVE
    setAssignGroupId('');
    setAssignMandatory(item.isMandatoryOfficial);
    setAssignCredits(String(item.credits));
    setAssignMaxMarks(item.maxMarks != null ? String(item.maxMarks) : '');
    setAssignPassingMarks(item.passingMarks != null ? String(item.passingMarks) : '');
    setAssignDisplayOrder(String(item.displayOrder));
  };

  const handleAssignSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeSemester || (!assigningSubject && !editingAssignment)) return;
    setFeedback(null);
    if (!formSubmission.begin()) return;
    try {
      if (editingAssignment) {
        requireSavedResponse(await updateAssignment.mutateAsync({
          semesterId: activeSemester.id,
          assignmentId: editingAssignment.id,
          payload: {
            officialAssignmentCode: assignCode.trim() ? assignCode.trim().toUpperCase() : null,
            unitType: assignUnitType,
            requirementType: assignReqType,
            centralElectiveGroupId:
              assignReqType === 'ELECTIVE' && assignGroupId ? Number(assignGroupId) : null,
            isMandatoryOfficial: assignMandatory,
            credits: assignReqType === 'NON_CREDIT' ? 0 : Number(assignCredits),
            maxMarks: assignMaxMarks.trim() ? Number(assignMaxMarks) : null,
            passingMarks: assignPassingMarks.trim() ? Number(assignPassingMarks) : null,
            displayOrder: Number(assignDisplayOrder),
            expectedCurriculumVersion: curriculum.version,
          },
        }));
        await formSubmission.saved('Central subject assignment updated successfully');
        setEditingAssignment(null);
      } else if (assigningSubject) {
        requireSavedResponse(await assignSubject.mutateAsync({
          semesterId: activeSemester.id,
          payload: {
            centralSubjectId: assigningSubject.id,
            officialAssignmentCode: assignCode.trim() ? assignCode.trim().toUpperCase() : null,
            unitType: assignUnitType,
            requirementType: assignReqType,
            centralElectiveGroupId:
              assignReqType === 'ELECTIVE' && assignGroupId ? Number(assignGroupId) : null,
            isMandatoryOfficial: assignMandatory,
            credits: assignReqType === 'NON_CREDIT' ? 0 : Number(assignCredits),
            maxMarks: assignMaxMarks.trim() ? Number(assignMaxMarks) : null,
            passingMarks: assignPassingMarks.trim() ? Number(assignPassingMarks) : null,
            displayOrder: Number(assignDisplayOrder),
            expectedCurriculumVersion: curriculum.version,
          },
        }));
        await formSubmission.saved('Central subject assigned successfully');
        setAssigningSubject(null);
      }
    } catch (err) {
      if (await formSubmission.failed(err, 'Unable to save central curriculum changes')) handleMutationError(err);
    } finally {
      formSubmission.end();
    }
  };

  const handleRemoveAssignment = async (item: CentralCurriculumSubjectResponse) => {
    if (!activeSemester) return;
    setFeedback(null);
    try {
      await removeAssignment.mutateAsync({
        semesterId: activeSemester.id,
        assignmentId: item.id,
        expectedCurriculumVersion: curriculum.version,
      });
      setFeedback({ type: 'success', message: `Removed ${item.effectiveCode}.` });
    } catch (err) {
      handleMutationError(err);
    }
  };

  const handleCloneSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!cloneLabel.trim()) return;
    setFeedback(null);
    try {
      const cloned = await cloneCurriculum.mutateAsync({
        curriculumId: curriculum.id,
        payload: {
          versionLabel: cloneLabel.trim(),
          universityId: curriculum.universityId,
          platformDefault: curriculum.verificationStatus === 'PLATFORM_DEFAULT',
        },
      });
      setIsCloneModalOpen(false);
      navigate(`/admin/central-catalog/curricula/${cloned.id}`);
    } catch (err) {
      handleMutationError(err);
    }
  };

  const handleLifecycleConfirm = async () => {
    if (!confirmAction) return;
    setFeedback(null);
    try {
      const payload = { expectedCurriculumVersion: curriculum.version };
      if (confirmAction === 'verify') {
        await verifyCurriculum.mutateAsync(payload);
        setFeedback({ type: 'success', message: 'Template marked as VERIFIED_OFFICIAL.' });
      } else if (confirmAction === 'markDefault') {
        await markAsDefault.mutateAsync(payload);
        setFeedback({ type: 'success', message: 'Template marked as PLATFORM_DEFAULT.' });
      } else if (confirmAction === 'publish') {
        await publishCurriculum.mutateAsync(payload);
        setFeedback({ type: 'success', message: 'Template published successfully.' });
      } else {
        await archiveCurriculum.mutateAsync(payload);
        setFeedback({ type: 'success', message: 'Template archived successfully.' });
      }
      setConfirmAction(null);
    } catch (err) {
      setConfirmAction(null);
      handleMutationError(err);
    }
  };

  return (
    <PageContainer maxWidth="7xl">
      <div className="space-y-5">
        {/* Top Header */}
        <div className="flex flex-col gap-3 lg:flex-row lg:items-center lg:justify-between">
          <div className="space-y-1.5">
            <nav
              aria-label="Breadcrumb"
              className="flex flex-wrap items-center gap-1.5 text-xs text-content-secondary"
            >
              <Link to="/admin/dashboard" className="inline-flex items-center gap-1 hover:text-content-primary">
                <Home className="h-3.5 w-3.5" />
                <span>Central Academic</span>
              </Link>
              <ChevronRight className="h-3.5 w-3.5" />
              <Link
                to={`/admin/central-catalog/courses/${curriculum.centralCourseId}`}
                className="hover:text-content-primary"
              >
                Course #{curriculum.centralCourseId}
              </Link>
              <ChevronRight className="h-3.5 w-3.5" />
              <span className="font-semibold text-primary">Central Curriculum Builder</span>
            </nav>

            <div className="flex flex-wrap items-center gap-2.5">
              <Button
                size="sm"
                variant="outline"
                onClick={() =>
                  navigate(`/admin/central-catalog/courses/${curriculum.centralCourseId}`)
                }
              >
                <ArrowLeft className="mr-1 h-3.5 w-3.5" />
                Back
              </Button>
              <h1 className="text-xl font-bold text-content-primary">
                {curriculum.versionLabel} (v{curriculum.versionNumber})
              </h1>
              <StatusBadge
                variant={
                  curriculum.status === 'PUBLISHED'
                    ? 'success'
                    : curriculum.status === 'DRAFT'
                      ? 'warning'
                      : 'neutral'
                }
                label={CURRICULUM_STATUS_LABELS[curriculum.status]}
              />
              <StatusBadge
                variant={
                  curriculum.verificationStatus === 'VERIFIED_OFFICIAL'
                    ? 'success'
                    : curriculum.verificationStatus === 'PLATFORM_DEFAULT'
                      ? 'info'
                      : 'warning'
                }
                label={VERIFICATION_STATUS_LABELS[curriculum.verificationStatus]}
              />
            </div>
            <p className="text-xs text-content-secondary">
              Scheme: {curriculum.schemeLabel}
              {curriculum.academicYearRef ? ` · AY ${curriculum.academicYearRef}` : ''} ·{' '}
              {curriculum.durationSemesters} Semesters ·{' '}
              {isDraft
                ? 'Changes persist immediately per action.'
                : 'Read-only: published and archived templates cannot be edited.'}
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            {isDraft && curriculum.verificationStatus === 'UNVERIFIED' && (
              <>
                <Button
                  variant="outline"
                  disabled={isMutating}
                  onClick={() => setConfirmAction('markDefault')}
                >
                  <CheckCircle2 className="mr-1.5 h-4 w-4 text-primary" />
                  Mark Platform Default
                </Button>
                {curriculum.universityId != null && (
                  <Button
                    variant="outline"
                    disabled={isMutating}
                    onClick={() => setConfirmAction('verify')}
                  >
                    <ShieldCheck className="mr-1.5 h-4 w-4 text-emerald-600" />
                    Verify Official
                  </Button>
                )}
              </>
            )}
            {isDraft && curriculum.verificationStatus !== 'UNVERIFIED' && (
              <Button disabled={isMutating} onClick={() => setConfirmAction('publish')}>
                <Send className="mr-1.5 h-4 w-4" />
                Publish Curriculum
              </Button>
            )}
            {curriculum.status === 'PUBLISHED' && (
              <Button
                variant="outline"
                disabled={isMutating}
                onClick={() => setConfirmAction('archive')}
              >
                <Archive className="mr-1.5 h-4 w-4" />
                Archive
              </Button>
            )}
            <Button
              variant="outline"
              disabled={isMutating || cloneCurriculum.isPending}
              onClick={() => {
                setCloneLabel(`${curriculum.versionLabel} (Rev ${curriculum.versionNumber + 1})`);
                setIsCloneModalOpen(true);
              }}
            >
              <Copy className="mr-1.5 h-4 w-4" />
              Clone to New Draft
            </Button>
          </div>
        </div>

        {curriculum.status === 'PUBLISHED' && (
          <Alert variant="info">
            This central curriculum template is published and immutable to protect college adoption provenance. Use <strong>Clone to New Draft</strong> to prepare a new revision for future selections.
          </Alert>
        )}
        {curriculum.status === 'ARCHIVED' && (
          <Alert variant="warning">
            This central curriculum template is archived and cannot be edited or newly adopted. Use <strong>Clone to New Draft</strong> to create a new editable draft.
          </Alert>
        )}

        {staleConflictDetected && (
          <Alert variant="warning">
            <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
              <span>
                This curriculum version was modified elsewhere. Reload the latest version before
                retrying your edit.
              </span>
              <Button
                size="sm"
                variant="outline"
                onClick={async () => {
                  await refetch();
                  setStaleConflictDetected(false);
                  setFeedback(null);
                }}
              >
                Reload Latest Version
              </Button>
            </div>
          </Alert>
        )}

        {feedback && (
          <Alert variant={feedback.type} onClose={() => setFeedback(null)}>
            {feedback.message}
          </Alert>
        )}

        {/* Approved Three-Section Workspace */}
        <div className="grid grid-cols-1 gap-5 lg:grid-cols-12">
          {/* 1. Subject Bank (Left) */}
          <Card className="lg:col-span-3 p-4 flex flex-col gap-3 h-fit">
            <div className="flex items-center justify-between">
              <h2 className="text-sm font-semibold text-content-primary flex items-center gap-1.5">
                <BookOpen className="h-4 w-4 text-primary" />
                Central Subject Bank
              </h2>
            </div>
            <div className="relative">
              <Search className="pointer-events-none absolute left-2.5 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-content-secondary" />
              <Input
                placeholder="Search code or name..."
                value={subjectSearch}
                onChange={(e) => setSubjectSearch(e.target.value)}
                className="pl-8 text-xs"
              />
            </div>
            <Select
              value={unitFilter}
              options={[
                { value: '', label: 'All Unit Types' },
                ...(Object.keys(UNIT_TYPE_LABELS) as AcademicUnitType[]).map((v) => ({
                  value: v,
                  label: UNIT_TYPE_LABELS[v],
                })),
              ]}
              onChange={(e) => setUnitFilter(e.target.value as '' | AcademicUnitType)}
            />
            <div className="max-h-[440px] overflow-y-auto space-y-2 pr-1">
              {filteredBankSubjects.length === 0 ? (
                <p className="text-xs text-content-secondary py-6 text-center">
                  No active central subjects found for this university.
                </p>
              ) : (
                filteredBankSubjects.map((subj) => (
                  <div
                    key={subj.id}
                    className="rounded-lg border border-line bg-subtle/40 p-2.5 flex items-start justify-between gap-2"
                  >
                    <div className="min-w-0">
                      <div className="flex items-center gap-1.5">
                        <span className="font-mono text-xs font-semibold text-primary">
                          {subj.officialCode}
                        </span>
                        <span className="text-[10px] uppercase rounded bg-surface px-1.5 py-0.5 border border-line text-content-secondary">
                          {UNIT_TYPE_LABELS[subj.defaultUnitType]}
                        </span>
                      </div>
                      <div className="text-xs font-medium text-content-primary truncate mt-0.5">
                        {subj.officialName}
                      </div>
                      <div className="text-[10px] text-content-secondary">{subj.contextKey}</div>
                    </div>
                    {isDraft && (
                      <Button
                        size="sm"
                        variant="outline"
                        disabled={isMutating || !activeSemester}
                        onClick={() => handleOpenAssignModal(subj)}
                        title="Assign to active semester"
                      >
                        <Plus className="h-3.5 w-3.5" />
                      </Button>
                    )}
                  </div>
                ))
              )}
            </div>
          </Card>

          {/* 2. Curriculum Structure & Semester Assignments (Center) */}
          <Card className="lg:col-span-6 p-4 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-line pb-3">
              <div className="flex flex-wrap gap-1.5">
                {semesters.map((sem) => (
                  <button
                    key={sem.id}
                    type="button"
                    onClick={() => setSelectedSemesterId(sem.id)}
                    className={clsx(
                      'rounded-lg px-3 py-1.5 text-xs font-semibold transition-colors border',
                      activeSemester?.id === sem.id
                        ? 'bg-primary text-white border-primary'
                        : 'bg-surface text-content-secondary border-line hover:text-content-primary'
                    )}
                  >
                    Sem {sem.semesterNumber} ({sem.subjects.length})
                  </button>
                ))}
              </div>
              {isDraft && semesters.length < curriculum.durationSemesters && (
                <Button size="sm" variant="outline" disabled={isMutating} onClick={handleOpenAddSemester}>
                  <Plus className="mr-1 h-3.5 w-3.5" />
                  Add Semester
                </Button>
              )}
            </div>

            {!activeSemester ? (
              <EmptyState
                title="No semesters configured"
                description="Add semesters (1 through curriculum duration) to assign central subjects and elective groups."
                action={
                  isDraft ? (
                    <Button onClick={handleOpenAddSemester}>
                      <Plus className="mr-1.5 h-4 w-4" />
                      Add Semester 1
                    </Button>
                  ) : undefined
                }
              />
            ) : (
              <div className="space-y-4">
                <div className="flex items-center justify-between">
                  <div>
                    <h3 className="text-sm font-semibold text-content-primary">
                      {activeSemester.name} (Semester {activeSemester.semesterNumber})
                    </h3>
                    <p className="text-xs text-content-secondary">
                      {activeSemester.subjects.length} subject assignment(s) ·{' '}
                      {activeSemester.electiveGroups.length} elective group(s)
                    </p>
                  </div>
                  {isDraft && (
                    <Button
                      size="sm"
                      variant="outline"
                      disabled={isMutating}
                      onClick={() => setIsGroupModalOpen(true)}
                    >
                      <Plus className="mr-1 h-3.5 w-3.5" />
                      Add Elective Group
                    </Button>
                  )}
                </div>

                {/* Elective Groups */}
                {activeSemester.electiveGroups.length > 0 && (
                  <div className="space-y-2">
                    <h4 className="text-xs font-semibold uppercase tracking-wide text-content-secondary">
                      Elective Groups
                    </h4>
                    <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
                      {activeSemester.electiveGroups.map((eg) => (
                        <div
                          key={eg.id}
                          className="rounded-lg border border-line bg-subtle/40 p-2.5 text-xs flex items-start justify-between gap-2"
                        >
                          <div>
                            <div className="font-semibold text-content-primary">
                              {eg.code} — {eg.name}
                            </div>
                            <div className="text-content-secondary mt-0.5">
                              Select {eg.minSelectCount}–{eg.maxSelectCount} · Required Credits:{' '}
                              <strong>{eg.requiredCredits}</strong>
                            </div>
                          </div>
                          {isDraft && (
                            <div className="flex items-center gap-1 shrink-0">
                              <button
                                type="button"
                                title="Edit Elective Group"
                                onClick={() => handleOpenEditGroup(eg)}
                                className="p-1 text-content-secondary hover:text-primary"
                              >
                                <Edit className="h-3.5 w-3.5" />
                              </button>
                              <button
                                type="button"
                                title="Delete Elective Group"
                                onClick={() => handleDeleteGroup(eg)}
                                className="p-1 text-content-secondary hover:text-rose-600"
                              >
                                <Trash2 className="h-3.5 w-3.5" />
                              </button>
                            </div>
                          )}
                        </div>
                      ))}
                    </div>
                  </div>
                )}

                {/* Subject Assignments */}
                {activeSemester.subjects.length === 0 ? (
                  <p className="text-xs text-content-secondary py-6 text-center border border-dashed border-line rounded-xl">
                    No subjects assigned to this semester yet. Select a subject from the Central
                    Subject Bank on the left.
                  </p>
                ) : (
                  <div className="overflow-x-auto">
                    <table className="w-full text-left text-xs">
                      <thead className="border-b border-line bg-subtle/60 font-semibold uppercase text-content-secondary">
                        <tr>
                          <th className="px-3 py-2">#</th>
                          <th className="px-3 py-2">Subject</th>
                          <th className="px-3 py-2">Unit / Req</th>
                          <th className="px-3 py-2">Credits</th>
                          <th className="px-3 py-2">Marks</th>
                          {isDraft && <th className="px-3 py-2 text-right">Actions</th>}
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-line">
                        {activeSemester.subjects.map((item) => (
                          <tr key={item.id}>
                            <td className="px-3 py-2 text-content-secondary">{item.displayOrder}</td>
                            <td className="px-3 py-2">
                              <div className="font-semibold text-content-primary">
                                {item.effectiveCode} — {item.officialSubjectName}
                              </div>
                              {item.isMandatoryOfficial && (
                                <span
                                  title={
                                    curriculum.verificationStatus === 'VERIFIED_OFFICIAL'
                                      ? 'Protected official requirement'
                                      : 'Protected core requirement in reference template (not yet officially verified)'
                                  }
                                  className={clsx(
                                    'inline-flex items-center gap-1 text-[10px] font-semibold',
                                    curriculum.verificationStatus === 'VERIFIED_OFFICIAL'
                                      ? 'text-emerald-700 dark:text-emerald-300'
                                      : curriculum.verificationStatus === 'PLATFORM_DEFAULT'
                                        ? 'text-sky-700 dark:text-sky-300'
                                        : 'text-amber-700 dark:text-amber-300'
                                  )}
                                >
                                  <Lock className="h-2.5 w-2.5" />
                                  {curriculum.verificationStatus === 'VERIFIED_OFFICIAL'
                                    ? 'Mandatory Official'
                                    : curriculum.verificationStatus === 'PLATFORM_DEFAULT'
                                      ? 'Mandatory Reference'
                                      : 'Mandatory Core (Unverified Draft)'}
                                </span>
                              )}
                            </td>
                            <td className="px-3 py-2">
                              <div>{UNIT_TYPE_LABELS[item.unitType]}</div>
                              <div className="text-content-secondary">
                                {REQUIREMENT_TYPE_LABELS[item.requirementType]}
                              </div>
                            </td>
                            <td className="px-3 py-2 font-mono font-semibold">{item.credits}</td>
                            <td className="px-3 py-2 text-content-secondary">
                              {item.maxMarks != null
                                ? `${item.passingMarks ?? '—'} / ${item.maxMarks}`
                                : '—'}
                            </td>
                            {isDraft && (
                              <td className="px-3 py-2 text-right whitespace-nowrap">
                                <button
                                  type="button"
                                  title="Edit Assignment"
                                  onClick={() => handleOpenEditAssignment(item)}
                                  className="p-1 text-content-secondary hover:text-primary mr-1"
                                >
                                  <Edit className="h-3.5 w-3.5" />
                                </button>
                                <button
                                  type="button"
                                  title="Remove Assignment"
                                  onClick={() => handleRemoveAssignment(item)}
                                  className="p-1 text-content-secondary hover:text-rose-600"
                                >
                                  <Trash2 className="h-3.5 w-3.5" />
                                </button>
                              </td>
                            )}
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            )}
          </Card>

          {/* 3. Summary & Validation (Right) */}
          <div className="lg:col-span-3 space-y-4">
            <Card className="p-4 space-y-3">
              <h2 className="text-sm font-semibold text-content-primary">Curriculum Summary</h2>
              <dl className="space-y-2 text-xs">
                <div className="flex justify-between">
                  <dt className="text-content-secondary">Configured Semesters</dt>
                  <dd className="font-semibold text-content-primary">
                    {summaryStats.configuredSemesters} / {curriculum.durationSemesters}
                  </dd>
                </div>
                <div className="flex justify-between">
                  <dt className="text-content-secondary">Total Assignments</dt>
                  <dd className="font-semibold text-content-primary">
                    {summaryStats.totalAssignments}
                  </dd>
                </div>
                <div className="flex justify-between">
                  <dt className="text-content-secondary">Required Credits</dt>
                  <dd className="font-mono font-semibold text-primary">
                    {summaryStats.totalRequiredCredits.toFixed(2)}
                  </dd>
                </div>
                <div className="flex justify-between">
                  <dt className="text-content-secondary">Template Version</dt>
                  <dd className="font-mono">v{curriculum.versionNumber}</dd>
                </div>
              </dl>
              {curriculum.syllabusSourceTitle && (
                <div className="pt-2 border-t border-line text-xs">
                  <div className="text-content-secondary">Syllabus Source</div>
                  <div className="font-medium text-content-primary mt-0.5">
                    {curriculum.syllabusSourceTitle}
                  </div>
                  {curriculum.syllabusSourceUrl && (
                    <a
                      href={curriculum.syllabusSourceUrl}
                      target="_blank"
                      rel="noreferrer"
                      className="inline-flex items-center gap-1 text-primary hover:underline mt-1"
                    >
                      Open Source <ExternalLink className="h-3 w-3" />
                    </a>
                  )}
                </div>
              )}
            </Card>

            <Card className="p-4 space-y-2.5">
              <h2 className="text-sm font-semibold text-content-primary">Publication Readiness</h2>
              {curriculum.status === 'ARCHIVED' ? (
                <p className="text-xs text-content-secondary">
                  Archived template — retired from future college selection. Clone to create a new draft.
                </p>
              ) : curriculum.readiness ? (
                curriculum.readiness.ready ? (
                  <div className="flex items-center gap-2 text-xs text-emerald-600 font-medium">
                    <CheckCircle2 className="h-4 w-4 shrink-0" />
                    <span>All structural, elective, and provenance checks passed. Ready to publish.</span>
                  </div>
                ) : (
                  <ul className="space-y-2 text-xs">
                    {curriculum.readiness.issues.map((issue, idx) => (
                      <li key={`${issue.code}-${idx}`} className="flex items-start gap-2 text-amber-700 dark:text-amber-300">
                        <AlertTriangle className="h-4 w-4 shrink-0 mt-0.5" />
                        <span>{issue.message}</span>
                      </li>
                    ))}
                  </ul>
                )
              ) : (
                <ul className="space-y-2 text-xs">
                  <li className="flex items-center gap-2">
                    <CheckCircle2
                      className={clsx(
                        'h-4 w-4 shrink-0',
                        summaryStats.configuredSemesters === curriculum.durationSemesters
                          ? 'text-emerald-600'
                          : 'text-content-secondary/40'
                      )}
                    />
                    <span>All {curriculum.durationSemesters} semesters configured</span>
                  </li>
                  <li className="flex items-center gap-2">
                    <CheckCircle2
                      className={clsx(
                        'h-4 w-4 shrink-0',
                        summaryStats.configuredSemesters > 0 && summaryStats.emptySemesters === 0
                          ? 'text-emerald-600'
                          : 'text-content-secondary/40'
                      )}
                    />
                    <span>Each semester has at least 1 assignment</span>
                  </li>
                  <li className="flex items-center gap-2">
                    <CheckCircle2
                      className={clsx(
                        'h-4 w-4 shrink-0',
                        curriculum.verificationStatus !== 'UNVERIFIED'
                          ? 'text-emerald-600'
                          : 'text-content-secondary/40'
                      )}
                    />
                    <span>Marked {VERIFICATION_STATUS_LABELS[curriculum.verificationStatus]}</span>
                  </li>
                </ul>
              )}
            </Card>
          </div>
        </div>
      </div>

      {/* Add Semester Modal */}
      <Modal
        isOpen={isSemModalOpen}
        formFeedback={formSubmission}
        onClose={() => setIsSemModalOpen(false)}
        title="Add Central Semester"
        size="sm"
      >
        <form onSubmit={handleAddSemesterSubmit} className="space-y-4">
          <Input
            label="Semester Number *"
            type="number"
            min={1}
            max={curriculum.durationSemesters}
            value={semNumber}
            onChange={(e) => setSemNumber(e.target.value)}
            required
          />
          <Input
            label="Semester Name *"
            value={semName}
            onChange={(e) => setSemName(e.target.value)}
            required
          />
          <div className="flex justify-end gap-2 pt-2 border-t border-line">
            <Button type="button" variant="outline" onClick={() => setIsSemModalOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" isLoading={formSubmission.busy || addSemester.isPending} disabled={Boolean(formSubmission.reconciliationMessage)}>
              Add Semester
            </Button>
          </div>
        </form>
      </Modal>

      {/* Add / Edit Elective Group Modal */}
      <Modal
        isOpen={isGroupModalOpen}
        formFeedback={formSubmission}
        onClose={() => {
          setIsGroupModalOpen(false);
          setEditingGroup(null);
        }}
        title={editingGroup ? `Edit Elective Group ${editingGroup.code}` : 'Add Central Elective Group'}
        size="md"
      >
        <form onSubmit={handleSaveElectiveGroupSubmit} className="space-y-4">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <Input
              label="Group Code *"
              placeholder="e.g. OEG1"
              value={egCode}
              onChange={(e) => setEgCode(e.target.value)}
              required
            />
            <Input
              label="Group Name *"
              placeholder="e.g. Open Elective I"
              value={egName}
              onChange={(e) => setEgName(e.target.value)}
              required
            />
          </div>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
            <Input
              label="Min Select *"
              type="number"
              min={1}
              value={egMin}
              onChange={(e) => setEgMin(e.target.value)}
              required
            />
            <Input
              label="Max Select *"
              type="number"
              min={1}
              value={egMax}
              onChange={(e) => setEgMax(e.target.value)}
              required
            />
            <Input
              label="Required Credits *"
              type="number"
              step="0.01"
              min={0}
              value={egCredits}
              onChange={(e) => setEgCredits(e.target.value)}
              required
            />
          </div>
          <div className="flex justify-end gap-2 pt-2 border-t border-line">
            <Button type="button" variant="outline" onClick={() => setIsGroupModalOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" isLoading={formSubmission.busy || addElectiveGroup.isPending || updateElectiveGroup.isPending} disabled={Boolean(formSubmission.reconciliationMessage)}>
              {editingGroup ? 'Save Elective Group' : 'Add Elective Group'}
            </Button>
          </div>
        </form>
      </Modal>

      {/* Assign / Edit Central Subject Modal */}
      <Modal
        isOpen={Boolean(assigningSubject) || Boolean(editingAssignment)}
        formFeedback={formSubmission}
        onClose={() => {
          setAssigningSubject(null);
          setEditingAssignment(null);
        }}
        title={
          editingAssignment
            ? `Edit ${editingAssignment.effectiveCode} — ${editingAssignment.officialSubjectName}`
            : `Assign ${assigningSubject?.officialCode ?? ''} — ${assigningSubject?.officialName ?? ''}`
        }
        size="lg"
      >
        <form onSubmit={handleAssignSubmit} className="space-y-4">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <Input
              label="Official Assignment Code (Optional)"
              placeholder={assigningSubject?.officialCode}
              value={assignCode}
              onChange={(e) => setAssignCode(e.target.value)}
            />
            <Input
              label="Display Order *"
              type="number"
              min={1}
              value={assignDisplayOrder}
              onChange={(e) => setAssignDisplayOrder(e.target.value)}
              required
            />
          </div>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <Select
              label="Unit Type *"
              value={assignUnitType}
              options={(Object.keys(UNIT_TYPE_LABELS) as AcademicUnitType[]).map((v) => ({
                value: v,
                label: UNIT_TYPE_LABELS[v],
              }))}
              onChange={(e) => setAssignUnitType(e.target.value as AcademicUnitType)}
            />
            <Select
              label="Requirement Type *"
              value={assignReqType}
              options={(Object.keys(REQUIREMENT_TYPE_LABELS) as CurriculumRequirementType[]).map(
                (v) => ({
                  value: v,
                  label: REQUIREMENT_TYPE_LABELS[v],
                })
              )}
              onChange={(e) => setAssignReqType(e.target.value as CurriculumRequirementType)}
            />
          </div>
          {assignReqType === 'ELECTIVE' && activeSemester && (
            <Select
              label="Elective Group *"
              value={assignGroupId}
              options={[
                { value: '', label: 'Select Elective Group...' },
                ...activeSemester.electiveGroups.map((eg) => ({
                  value: String(eg.id),
                  label: `${eg.code} — ${eg.name}`,
                })),
              ]}
              onChange={(e) => setAssignGroupId(e.target.value)}
            />
          )}
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
            <Input
              label="Credits *"
              type="number"
              step="0.01"
              min={0}
              disabled={assignReqType === 'NON_CREDIT'}
              value={assignReqType === 'NON_CREDIT' ? '0.00' : assignCredits}
              onChange={(e) => setAssignCredits(e.target.value)}
              required
            />
            <Input
              label="Max Marks (Optional)"
              type="number"
              step="0.01"
              min={1}
              value={assignMaxMarks}
              onChange={(e) => setAssignMaxMarks(e.target.value)}
            />
            <Input
              label="Passing Marks (Optional)"
              type="number"
              step="0.01"
              min={0}
              value={assignPassingMarks}
              onChange={(e) => setAssignPassingMarks(e.target.value)}
            />
          </div>
          <label className="flex items-center gap-2 text-xs font-medium text-content-primary">
            <input
              type="checkbox"
              checked={assignMandatory}
              onChange={(e) => setAssignMandatory(e.target.checked)}
              className="rounded border-line"
            />
            {curriculum.verificationStatus === 'VERIFIED_OFFICIAL'
              ? 'Mandatory Official Requirement (protected from college removal or downgrade)'
              : 'Mandatory Reference Requirement (protected from college removal or downgrade upon adoption)'}
          </label>
          <div className="flex justify-end gap-2 pt-2 border-t border-line">
            <Button type="button" variant="outline" onClick={() => setAssigningSubject(null)}>
              Cancel
            </Button>
            <Button
              type="submit"
              isLoading={formSubmission.busy || assignSubject.isPending || updateAssignment.isPending} disabled={Boolean(formSubmission.reconciliationMessage)}
            >
              {editingAssignment ? 'Save Assignment' : 'Assign Subject'}
            </Button>
          </div>
        </form>
      </Modal>

      {/* Clone Central Curriculum Modal */}
      <Modal
        isOpen={isCloneModalOpen}
        onClose={() => setIsCloneModalOpen(false)}
        title="Clone Template to New Draft"
        size="sm"
      >
        <form onSubmit={handleCloneSubmit} className="space-y-4">
          <Input
            label="New Version Label *"
            value={cloneLabel}
            onChange={(e) => setCloneLabel(e.target.value)}
            required
          />
          <div className="flex justify-end gap-2 pt-2 border-t border-line">
            <Button type="button" variant="outline" onClick={() => setIsCloneModalOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" isLoading={cloneCurriculum.isPending}>
              Clone Draft
            </Button>
          </div>
        </form>
      </Modal>

      <CentralConfirmModal
        isOpen={Boolean(confirmAction)}
        onClose={() => setConfirmAction(null)}
        onConfirm={handleLifecycleConfirm}
        title={
          confirmAction === 'verify'
            ? 'Verify Official Template?'
            : confirmAction === 'markDefault'
              ? 'Mark as Platform Default?'
              : confirmAction === 'publish'
                ? 'Publish Central Curriculum?'
                : 'Archive Central Curriculum?'
        }
        message={
          confirmAction === 'verify'
            ? 'Marks this draft template as VERIFIED_OFFICIAL against an applicable official university academic scheme so it can be published.'
            : confirmAction === 'markDefault'
              ? 'Marks this draft template as PLATFORM_DEFAULT (an Acadlytic-provided reference template, not official university certification) so it can be published for eligible college selection.'
              : confirmAction === 'publish'
                ? 'Server-side publication validates all semesters, assignments, and elective feasibility. Published templates become immutable.'
                : 'Archiving makes this template read-only historical reference.'
        }
        confirmLabel={
          confirmAction === 'verify'
            ? 'Verify Official'
            : confirmAction === 'markDefault'
              ? 'Mark Platform Default'
              : confirmAction === 'publish'
                ? 'Publish'
                : 'Archive'
        }
        confirmVariant={confirmAction === 'archive' ? 'danger' : 'primary'}
        isLoading={
          verifyCurriculum.isPending ||
          markAsDefault.isPending ||
          publishCurriculum.isPending ||
          archiveCurriculum.isPending
        }
      />
    </PageContainer>
  );
};
