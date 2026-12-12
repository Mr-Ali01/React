import React, { useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  AlertTriangle,
  ArrowLeft,
  ArrowUpRight,
  CheckCircle2,
  Play,
  Users,
} from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { EmptyState, KpiCard, StatusBadge } from '@/components/dashboard';
import {
  Alert,
  Button,
  Card,
  Input,
  LoadingSpinner,
  Select,
} from '@/components/ui';
import { useCourses } from '@/hooks/useAcademic';
import { useAcademicYears } from '@/hooks/useAcademicYears';
import { useBatchSections, useCourseBatches } from '@/hooks/useBatchSectionMentor';
import {
  getStudentErrorMessage,
  useBulkPromotionPreview,
  useExecuteBulkPromotion,
  useSemesterAllocationPreview,
} from '@/hooks/useStudents';
import type { BulkPromotionExecuteResponse } from '@/types/students';

export const SemesterPromotionPage: React.FC = () => {
  const navigate = useNavigate();
  const { data: coursesPage } = useCourses({ page: 0, size: 100 });
  const { data: yearsPage } = useAcademicYears({ status: 'ACTIVE', page: 0, size: 100 });

  const [courseId, setCourseId] = useState('');
  const [batchId, setBatchId] = useState('');
  const [sectionId, setSectionId] = useState('');
  const [fromSemester, setFromSemester] = useState('1');
  const [targetAcademicYearId, setTargetAcademicYearId] = useState('');
  const [selectedEnrollmentIds, setSelectedEnrollmentIds] = useState<number[]>([]);
  const [selectedElectiveIds, setSelectedElectiveIds] = useState<number[]>([]);
  const [remarks, setRemarks] = useState('');
  const [execResult, setExecResult] = useState<BulkPromotionExecuteResponse | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const parsedCourseId = courseId ? Number(courseId) : null;
  const parsedBatchId = batchId ? Number(batchId) : null;
  const parsedFromSem = Math.max(1, Number(fromSemester) || 1);
  const parsedTargetAyId = targetAcademicYearId ? Number(targetAcademicYearId) : null;

  const { data: batchesPage } = useCourseBatches({
    courseId: parsedCourseId ?? '',
    page: 0,
    size: 100,
  });
  const { data: sectionsPage } = useBatchSections({
    batchId: parsedBatchId ?? '',
    page: 0,
    size: 100,
  });

  const previewParams =
    parsedCourseId && parsedBatchId && parsedTargetAyId
      ? {
          courseId: parsedCourseId,
          batchId: parsedBatchId,
          fromSemesterNumber: parsedFromSem,
          sectionId: sectionId ? Number(sectionId) : ('' as const),
          targetAcademicYearId: parsedTargetAyId,
        }
      : null;

  const {
    data: preview,
    isLoading: previewLoading,
    isError: previewError,
    error: previewErrObj,
    refetch: refetchPreview,
  } = useBulkPromotionPreview(previewParams);

  const nextSemPreviewNumber = preview?.toSemesterNumber ?? null;
  const { data: allocationPreview } = useSemesterAllocationPreview(
    parsedBatchId,
    nextSemPreviewNumber
  );

  const executeMutation = useExecuteBulkPromotion();

  const activeCourses = useMemo(
    () => (coursesPage?.content ?? []).filter((c) => c.status === 'ACTIVE'),
    [coursesPage]
  );

  const eligibleCandidates = useMemo(
    () => (preview?.candidates ?? []).filter((c) => c.eligible),
    [preview]
  );

  const toggleEnrollment = (id: number) => {
    setSelectedEnrollmentIds((prev) =>
      prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]
    );
  };

  const handleSelectAllEligible = () => {
    if (selectedEnrollmentIds.length === eligibleCandidates.length) {
      setSelectedEnrollmentIds([]);
    } else {
      setSelectedEnrollmentIds(eligibleCandidates.map((c) => c.enrollmentId));
    }
  };

  const handleExecute = async () => {
    if (!preview || !parsedCourseId || !parsedBatchId || !parsedTargetAyId) return;
    setErrorMsg(null);
    const items = preview.candidates
      .filter((c) => c.eligible && selectedEnrollmentIds.includes(c.enrollmentId))
      .map((c) => ({
        enrollmentId: c.enrollmentId,
        expectedEnrollmentVersion: c.enrollmentVersion,
      }));
    if (items.length === 0) {
      setErrorMsg('Select at least one eligible student to promote.');
      return;
    }
    try {
      const result = await executeMutation.mutateAsync({
        courseId: parsedCourseId,
        batchId: parsedBatchId,
        fromSemesterNumber: parsedFromSem,
        targetAcademicYearId: parsedTargetAyId,
        items,
        selectedElectiveCurriculumSubjectIds: selectedElectiveIds,
        remarks: remarks.trim() || null,
      });
      setExecResult(result);
      setSelectedEnrollmentIds([]);
      await refetchPreview();
    } catch (err) {
      setErrorMsg(getStudentErrorMessage(err, 'Unable to execute semester promotion.'));
    }
  };

  return (
    <PageContainer
      title="Semester Promotion"
      subtitle="Evaluate eligible students against their pinned curriculum and promote them to the next semester."
      breadcrumbs={[{ label: 'Students', href: '/college/students' }, { label: 'Semester Promotion' }]}
      actions={
        <Button type="button" variant="secondary" onClick={() => navigate('/college/students')}>
          <ArrowLeft className="h-4 w-4 mr-1.5" />
          Student Directory
        </Button>
      }
    >
      <div className="space-y-6">
        {errorMsg && <Alert variant="error">{errorMsg}</Alert>}

        {/* Scope Filters */}
        <Card title="1. Select Promotion Scope">
          <div className="p-4 grid grid-cols-1 md:grid-cols-5 gap-4">
            <Select
              label="Course *"
              value={courseId}
              onChange={(e) => {
                setCourseId(e.target.value);
                setBatchId('');
                setSectionId('');
                setSelectedEnrollmentIds([]);
                setSelectedElectiveIds([]);
                setExecResult(null);
              }}
              options={[
                { value: '', label: 'Select Course' },
                ...activeCourses.map((c) => ({
                  value: String(c.id),
                  label: `${c.code} — ${c.name}`,
                })),
              ]}
            />
            <Select
              label="Batch *"
              value={batchId}
              onChange={(e) => {
                setBatchId(e.target.value);
                setSectionId('');
                setSelectedEnrollmentIds([]);
                setSelectedElectiveIds([]);
                setExecResult(null);
              }}
              options={[
                { value: '', label: parsedCourseId ? 'Select Batch' : 'Select Course first' },
                ...(batchesPage?.content ?? []).map((b) => ({
                  value: String(b.id),
                  label: `${b.code} (${b.academicYearCode})`,
                })),
              ]}
            />
            <Select
              label="Section (Optional)"
              value={sectionId}
              onChange={(e) => {
                setSectionId(e.target.value);
                setSelectedEnrollmentIds([]);
              }}
              options={[
                { value: '', label: 'All Sections' },
                ...(sectionsPage?.content ?? []).map((s) => ({
                  value: String(s.id),
                  label: `${s.code} — ${s.name}`,
                })),
              ]}
            />
            <Input
              label="From Semester *"
              type="number"
              min={1}
              value={fromSemester}
              onChange={(e) => {
                setFromSemester(e.target.value);
                setSelectedEnrollmentIds([]);
                setSelectedElectiveIds([]);
              }}
            />
            <Select
              label="Target Academic Year *"
              value={targetAcademicYearId}
              onChange={(e) => {
                setTargetAcademicYearId(e.target.value);
                setSelectedEnrollmentIds([]);
              }}
              options={[
                { value: '', label: 'Select Academic Year' },
                ...(yearsPage?.content ?? []).map((ay) => ({
                  value: String(ay.id),
                  label: ay.code,
                })),
              ]}
            />
          </div>
        </Card>

        {/* KPIs */}
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          <KpiCard
            label="Students Evaluated"
            value={preview ? String(preview.totalEvaluated) : '0'}
            helperText="Enrollments in selected scope"
            icon={Users}
            tone="info"
          />
          <KpiCard
            label="Eligible for Promotion"
            value={preview ? String(preview.eligibleCount) : '0'}
            helperText={
              preview?.toSemesterNumber
                ? `Will move to Semester ${preview.toSemesterNumber}`
                : 'No next semester'
            }
            icon={CheckCircle2}
            tone="success"
          />
          <KpiCard
            label="Ineligible / Exceptions"
            value={preview ? String(preview.ineligibleCount) : '0'}
            helperText="Hold, non-active, or final sem"
            icon={AlertTriangle}
            tone="warning"
          />
          <KpiCard
            label="Completed Promotions"
            value={execResult ? String(execResult.succeededCount) : '0'}
            helperText="Promoted in latest run"
            icon={ArrowUpRight}
            tone="info"
          />
        </div>

        {/* Preview & Candidate Selection */}
        {previewLoading ? (
          <div className="py-10 flex justify-center">
            <LoadingSpinner />
          </div>
        ) : previewError ? (
          <Alert variant="error">
            {getStudentErrorMessage(previewErrObj, 'Unable to load promotion preview.')}
          </Alert>
        ) : !preview ? (
          <Card title="2. Eligibility Preview">
            <div className="p-6">
              <EmptyState
                title="Select Course, Batch, Semester, and Target Academic Year"
                description="Eligible and ineligible students will be evaluated against their pinned curriculum."
              />
            </div>
          </Card>
        ) : (
          <Card title={`2. Candidate Eligibility Preview (${preview.batchCode}: Sem ${preview.fromSemesterNumber} → ${preview.toSemesterNumber ? `Sem ${preview.toSemesterNumber}` : 'Final'})`}>
            <div className="p-4 space-y-4">
              {preview.candidates.length === 0 ? (
                <EmptyState
                  title="No students found in this semester"
                  description="No enrollments are currently placed in the selected Course, Batch, and Semester."
                />
              ) : (
                <>
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <Button
                      type="button"
                      size="sm"
                      variant="secondary"
                      onClick={handleSelectAllEligible}
                      disabled={eligibleCandidates.length === 0}
                    >
                      {selectedEnrollmentIds.length === eligibleCandidates.length &&
                      eligibleCandidates.length > 0
                        ? 'Deselect All Eligible'
                        : `Select All Eligible (${eligibleCandidates.length})`}
                    </Button>
                    <span className="text-xs text-slate-500">
                      Selected: <strong>{selectedEnrollmentIds.length}</strong> student(s)
                    </span>
                  </div>

                  <div className="overflow-x-auto border border-slate-200 dark:border-slate-800 rounded-lg">
                    <table className="w-full text-sm text-left">
                      <thead className="bg-slate-50 dark:bg-slate-900/60 text-xs uppercase text-slate-500">
                        <tr>
                          <th className="px-3 py-2">Select</th>
                          <th className="px-3 py-2">Student ID</th>
                          <th className="px-3 py-2">Hall Ticket</th>
                          <th className="px-3 py-2">Student Name</th>
                          <th className="px-3 py-2">Section</th>
                          <th className="px-3 py-2">Sem Transition</th>
                          <th className="px-3 py-2">Lifecycle</th>
                          <th className="px-3 py-2">Eligibility</th>
                          <th className="px-3 py-2">Reason</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                        {preview.candidates.map((cand) => (
                          <tr key={cand.enrollmentId}>
                            <td className="px-3 py-2">
                              <input
                                type="checkbox"
                                aria-label={`Select ${cand.fullName}`}
                                disabled={!cand.eligible}
                                checked={selectedEnrollmentIds.includes(cand.enrollmentId)}
                                onChange={() => toggleEnrollment(cand.enrollmentId)}
                              />
                            </td>
                            <td className="px-3 py-2 font-mono">{cand.studentCode ?? '—'}</td>
                            <td className="px-3 py-2 font-mono">{cand.hallTicketNumber ?? '—'}</td>
                            <td className="px-3 py-2 font-medium">{cand.fullName}</td>
                            <td className="px-3 py-2">{cand.sectionCode ?? '—'}</td>
                            <td className="px-3 py-2">
                              Sem {cand.currentSemesterNumber} →{' '}
                              {cand.targetSemesterNumber ? `Sem ${cand.targetSemesterNumber}` : 'Final'}
                            </td>
                            <td className="px-3 py-2">
                              <StatusBadge
                                variant={cand.lifecycleStatus === 'ACTIVE' ? 'success' : 'warning'}
                                label={cand.lifecycleStatus}
                              />
                            </td>
                            <td className="px-3 py-2">
                              <StatusBadge
                                variant={cand.eligible ? 'success' : 'error'}
                                label={cand.eligible ? 'ELIGIBLE' : 'INELIGIBLE'}
                              />
                            </td>
                            <td className="px-3 py-2 text-xs text-slate-600 dark:text-slate-300">
                              {cand.ineligibilityReason ?? 'Ready for promotion'}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>

                  {/* Next Semester Elective Preview */}
                  {allocationPreview && allocationPreview.electiveGroups.length > 0 && (
                    <div className="rounded-lg border border-slate-200 dark:border-slate-800 p-4 space-y-3">
                      <div className="text-sm font-medium">
                        Semester {allocationPreview.semesterNumber} Elective Options (optional — leave unselected for Pending Selection)
                      </div>
                      {allocationPreview.electiveGroups.map((group) => (
                        <div key={group.electiveGroupId} className="space-y-1.5">
                          <div className="text-xs font-semibold">
                            {group.code} — {group.name} (Select {group.minSelectCount}–{group.maxSelectCount})
                          </div>
                          <div className="grid grid-cols-1 md:grid-cols-2 gap-2">
                            {group.options.map((opt) => (
                              <label
                                key={opt.curriculumSubjectId}
                                className="flex items-center gap-2 text-sm rounded border border-slate-200 dark:border-slate-800 px-3 py-1.5 cursor-pointer"
                              >
                                <input
                                  type="checkbox"
                                  checked={selectedElectiveIds.includes(opt.curriculumSubjectId)}
                                  onChange={() =>
                                    setSelectedElectiveIds((prev) =>
                                      prev.includes(opt.curriculumSubjectId)
                                        ? prev.filter((id) => id !== opt.curriculumSubjectId)
                                        : [...prev, opt.curriculumSubjectId]
                                    )
                                  }
                                />
                                <span className="font-mono text-xs">{opt.effectiveCode}</span>
                                <span className="flex-1">{opt.effectiveName}</span>
                              </label>
                            ))}
                          </div>
                        </div>
                      ))}
                    </div>
                  )}

                  {/* Confirm Promotion Bar */}
                  <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 pt-2 border-t border-slate-200 dark:border-slate-800">
                    <div className="flex-1 max-w-md">
                      <Input
                        label="Promotion Remarks (Optional)"
                        placeholder="e.g. Promoted to Semester 2 for AY 2027-2028"
                        value={remarks}
                        onChange={(e) => setRemarks(e.target.value)}
                      />
                    </div>
                    <Button
                      type="button"
                      disabled={executeMutation.isPending || selectedEnrollmentIds.length === 0}
                      onClick={handleExecute}
                    >
                      <Play className="h-4 w-4 mr-1.5" />
                      {executeMutation.isPending
                        ? 'Promoting...'
                        : `Promote ${selectedEnrollmentIds.length} Selected Student(s)`}
                    </Button>
                  </div>
                </>
              )}
            </div>
          </Card>
        )}

        {/* Execution Results */}
        {execResult && (
          <Card title="3. Promotion Execution Results">
            <div className="p-4 space-y-3">
              <div className="text-sm">
                Requested: <strong>{execResult.totalRequested}</strong> · Succeeded:{' '}
                <strong className="text-emerald-600">{execResult.succeededCount}</strong> · Skipped:{' '}
                <strong>{execResult.skippedCount}</strong> · Failed:{' '}
                <strong className="text-rose-600">{execResult.failedCount}</strong>
              </div>
              <div className="overflow-x-auto border border-slate-200 dark:border-slate-800 rounded-lg">
                <table className="w-full text-sm text-left">
                  <thead className="bg-slate-50 dark:bg-slate-900/60 text-xs uppercase text-slate-500">
                    <tr>
                      <th className="px-3 py-2">Student ID</th>
                      <th className="px-3 py-2">Student Name</th>
                      <th className="px-3 py-2">Outcome</th>
                      <th className="px-3 py-2">New Semester</th>
                      <th className="px-3 py-2">Details</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                    {execResult.results.map((r) => (
                      <tr key={r.enrollmentId}>
                        <td className="px-3 py-2 font-mono">{r.studentCode ?? '—'}</td>
                        <td className="px-3 py-2">{r.fullName || '—'}</td>
                        <td className="px-3 py-2">
                          <StatusBadge
                            variant={r.outcome === 'SUCCEEDED' ? 'success' : 'error'}
                            label={r.outcome}
                          />
                        </td>
                        <td className="px-3 py-2">
                          {r.newSemesterNumber ? `Semester ${r.newSemesterNumber}` : '—'}
                        </td>
                        <td className="px-3 py-2 text-xs text-slate-600 dark:text-slate-300">
                          {r.errorMessage ?? 'Promoted successfully'}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          </Card>
        )}
      </div>
    </PageContainer>
  );
};
