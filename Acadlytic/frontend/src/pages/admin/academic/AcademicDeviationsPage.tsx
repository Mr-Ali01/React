import React, { useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  ChevronRight,
  Home,
  Plus,
  Scale,
  Search,
  ShieldCheck,
} from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { EmptyState, StatusBadge } from '@/components/dashboard';
import { Alert, Button, Card, ErrorState, Input, LoadingSpinner, Select } from '@/components/ui';
import {
  DEVIATION_FIELD_LABELS,
  DEVIATION_STATUS_LABELS,
  getCentralAcademicErrorMessage,
  REQUIREMENT_TYPE_LABELS,
  UNIT_TYPE_LABELS,
} from '@/components/central-academic/centralAcademicLabels';
import { useColleges } from '@/hooks/useCollegeManagement';
import {
  useAuthorizeDeviation,
  useCollegeDeviationCurricula,
  useCollegeDeviationSubjects,
  useDeviations,
} from '@/hooks/useCentralAcademic';
import type {
  DeviationTargetField,
  SuperAdminDeviationSubjectResponse,
} from '@/types/centralAcademic';

const FIELD_OPTIONS = (Object.keys(DEVIATION_FIELD_LABELS) as DeviationTargetField[]).map(
  (value) => ({
    value,
    label: DEVIATION_FIELD_LABELS[value],
  })
);

function formatCreditValue(val: number | null | undefined): string {
  if (val === null || val === undefined) return '—';
  return Number(val).toFixed(2);
}

function formatMarksValue(val: number | null | undefined): string {
  if (val === null || val === undefined) return 'Not set';
  return Number(val).toFixed(2);
}

function getFieldComparison(
  subject: SuperAdminDeviationSubjectResponse | null,
  field: DeviationTargetField
): { official: string; current: string } {
  if (!subject) return { official: '—', current: '—' };
  switch (field) {
    case 'CREDITS':
      return {
        official: formatCreditValue(subject.officialCredits),
        current: formatCreditValue(subject.credits),
      };
    case 'MAX_MARKS':
      return {
        official: formatMarksValue(subject.officialMaxMarks),
        current: formatMarksValue(subject.maxMarks),
      };
    case 'PASSING_MARKS':
      return {
        official: formatMarksValue(subject.officialPassingMarks),
        current: formatMarksValue(subject.passingMarks),
      };
  }
}

export const AcademicDeviationsPage: React.FC = () => {
  const [searchParams] = useSearchParams();
  const initialCollege = searchParams.get('collegeId') ?? '';

  const [collegeSearch, setCollegeSearch] = useState('');
  const [selectedCollegeId, setSelectedCollegeId] = useState(initialCollege);
  const [selectedCurriculumId, setSelectedCurriculumId] = useState('');
  const [selectedSubjectId, setSelectedSubjectId] = useState('');

  // Grant Deviation Form State
  const [targetField, setTargetField] = useState<DeviationTargetField>('CREDITS');
  const [authorizedValue, setAuthorizedValue] = useState('');
  const [reason, setReason] = useState('');
  const [provenanceRef, setProvenanceRef] = useState('');
  const [feedback, setFeedback] = useState<{ type: 'success' | 'error'; message: string } | null>(
    null
  );

  const numericCollegeId = Number(selectedCollegeId) || 0;
  const numericCurriculumId = Number(selectedCurriculumId) || 0;
  const numericSubjectId = Number(selectedSubjectId) || 0;

  const { data: collegesPage, isLoading: collegesLoading } = useColleges({
    page: 0,
    size: 100,
    approvalStatus: 'APPROVED',
  });

  const filteredColleges = useMemo(() => {
    const list = collegesPage?.content ?? [];
    if (!collegeSearch.trim()) return list;
    const q = collegeSearch.trim().toLowerCase();
    return list.filter(
      (c) => c.name.toLowerCase().includes(q) || c.code.toLowerCase().includes(q)
    );
  }, [collegesPage?.content, collegeSearch]);

  const {
    data: eligibleCurricula,
    isLoading: curriculaLoading,
    isError: curriculaError,
    error: curriculaErrorObj,
  } = useCollegeDeviationCurricula(numericCollegeId, numericCollegeId > 0);

  const {
    data: officialSubjects,
    isLoading: subjectsLoading,
    isError: subjectsError,
    error: subjectsErrorObj,
  } = useCollegeDeviationSubjects(
    numericCollegeId,
    numericCurriculumId,
    numericCollegeId > 0 && numericCurriculumId > 0
  );

  const {
    data: deviations,
    isLoading: deviationsLoading,
    isError,
    error,
    refetch,
  } = useDeviations(
    numericCollegeId,
    numericCurriculumId,
    numericCollegeId > 0 && numericCurriculumId > 0
  );

  const authorizeMutation = useAuthorizeDeviation(numericCollegeId, numericCurriculumId);

  const selectedCurriculum = useMemo(
    () => (eligibleCurricula ?? []).find((c) => c.curriculumId === numericCurriculumId) ?? null,
    [eligibleCurricula, numericCurriculumId]
  );

  const selectedSubject = useMemo(
    () =>
      (officialSubjects ?? []).find((s) => s.curriculumSubjectId === numericSubjectId) ?? null,
    [officialSubjects, numericSubjectId]
  );

  const subjectsById = useMemo(() => {
    const map = new Map<number, SuperAdminDeviationSubjectResponse>();
    for (const s of officialSubjects ?? []) {
      map.set(s.curriculumSubjectId, s);
    }
    return map;
  }, [officialSubjects]);

  const fieldComparison = useMemo(
    () => getFieldComparison(selectedSubject, targetField),
    [selectedSubject, targetField]
  );

  const handleCollegeChange = (value: string) => {
    setSelectedCollegeId(value);
    setSelectedCurriculumId('');
    setSelectedSubjectId('');
    setAuthorizedValue('');
    setReason('');
    setProvenanceRef('');
    setFeedback(null);
  };

  const handleCurriculumChange = (value: string) => {
    setSelectedCurriculumId(value);
    setSelectedSubjectId('');
    setAuthorizedValue('');
    setReason('');
    setProvenanceRef('');
    setFeedback(null);
  };

  const handleSubjectChange = (value: string) => {
    setSelectedSubjectId(value);
    setAuthorizedValue('');
    setFeedback(null);
  };

  const handleAuthorizeSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    if (!numericCollegeId || !numericCurriculumId || !numericSubjectId) {
      setFeedback({
        type: 'error',
        message: 'Select a college, adopted DRAFT curriculum, and official subject assignment.',
      });
      return;
    }
    try {
      await authorizeMutation.mutateAsync({
        curriculumSubjectId: numericSubjectId,
        targetField,
        authorizedValue: authorizedValue.trim(),
        reason: reason.trim(),
        provenanceRef: provenanceRef.trim(),
      });
      setAuthorizedValue('');
      setReason('');
      setProvenanceRef('');
      setFeedback({
        type: 'success',
        message:
          'One-time deviation authorization granted. The College Owner/Admin can now apply this exact value to their DRAFT curriculum.',
      });
    } catch (err) {
      setFeedback({
        type: 'error',
        message: getCentralAcademicErrorMessage(err, 'Failed to grant deviation authorization.'),
      });
    }
  };

  return (
    <PageContainer maxWidth="7xl">
      <div className="space-y-6">
        {/* Breadcrumb & Header */}
        <div className="space-y-1.5">
          <nav
            aria-label="Breadcrumb"
            className="flex items-center gap-1.5 text-xs text-content-secondary"
          >
            <Link
              to="/admin/dashboard"
              className="inline-flex items-center gap-1 hover:text-content-primary"
            >
              <Home className="h-3.5 w-3.5" />
              <span>Central Academic</span>
            </Link>
            <ChevronRight className="h-3.5 w-3.5" />
            <span className="font-semibold text-primary">Academic Deviations</span>
          </nav>

          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-primary/10 text-primary">
              <Scale className="h-5 w-5" />
            </div>
            <div>
              <h1 className="text-2xl font-bold tracking-tight text-content-primary">
                Academic Deviation Authorization
              </h1>
              <p className="text-sm text-content-secondary">
                Grant one-time scoped official-value authorizations (Credits, Max Marks, Passing
                Marks) for a specific College DRAFT curriculum assignment.
              </p>
            </div>
          </div>
        </div>

        <Alert variant="warning">
          <strong>Academic Deviation Authorization Retired (BD-59-02):</strong> Routine
          official-value locks have been retired. College Owner/Admin users can independently modify
          local curriculum credits, marks, and subject assignments without requesting a deviation
          authorization. New authorization grants are disabled; existing historical records remain
          readable below.
        </Alert>

        {feedback && (
          <Alert variant={feedback.type} onClose={() => setFeedback(null)}>
            {feedback.message}
          </Alert>
        )}

        {/* Step 1: Select College & Adopted DRAFT Curriculum Context */}
        <Card className="p-5 space-y-4">
          <h2 className="text-sm font-semibold text-content-primary">
            1. Select College &amp; Adopted DRAFT Curriculum Context
          </h2>
          <div className="grid grid-cols-1 gap-3 md:grid-cols-12">
            <div className="md:col-span-3 relative">
              <Search className="pointer-events-none absolute left-3 top-9 h-3.5 w-3.5 text-content-secondary" />
              <Input
                label="Filter Colleges"
                placeholder="Filter by name or code..."
                value={collegeSearch}
                onChange={(e) => setCollegeSearch(e.target.value)}
                className="pl-8"
              />
            </div>
            <div className="md:col-span-4">
              <Select
                label="Approved College *"
                value={selectedCollegeId}
                disabled={collegesLoading}
                options={[
                  { value: '', label: 'Select College...' },
                  ...filteredColleges.map((c) => ({
                    value: String(c.id),
                    label: `${c.name} (${c.code})`,
                  })),
                ]}
                onChange={(e) => handleCollegeChange(e.target.value)}
              />
            </div>
            <div className="md:col-span-5">
              <Select
                label="Adopted Course / DRAFT Curriculum *"
                value={selectedCurriculumId}
                disabled={!numericCollegeId || curriculaLoading}
                options={[
                  {
                    value: '',
                    label: !numericCollegeId
                      ? 'Select a college first...'
                      : curriculaLoading
                        ? 'Loading adopted DRAFT curricula...'
                        : (eligibleCurricula?.length ?? 0) === 0
                          ? 'No adopted DRAFT curricula available'
                          : 'Select Adopted DRAFT Curriculum...',
                  },
                  ...(eligibleCurricula ?? []).map((c) => ({
                    value: String(c.curriculumId),
                    label: `${c.courseCode} — ${c.courseName} · ${c.versionLabel} (v${c.versionNumber})`,
                  })),
                ]}
                onChange={(e) => handleCurriculumChange(e.target.value)}
              />
            </div>
          </div>

          {curriculaError && (
            <Alert variant="error">
              {getCentralAcademicErrorMessage(
                curriculaErrorObj,
                'Failed to load adopted DRAFT curricula.'
              )}
            </Alert>
          )}
        </Card>

        {numericCollegeId > 0 && numericCurriculumId > 0 && (
          <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
            {/* Step 2: Grant Authorization Form */}
            <Card className="lg:col-span-5 p-5 space-y-4 h-fit">
              <div className="flex items-center gap-2 border-b border-line pb-3">
                <ShieldCheck className="h-4 w-4 text-primary" />
                <div>
                  <h2 className="text-sm font-semibold text-content-primary">
                    2. Authorize Official Value Deviation
                  </h2>
                  {selectedCurriculum && (
                    <p className="text-xs text-content-secondary">
                      {selectedCurriculum.courseCode} · {selectedCurriculum.versionLabel} (v
                      {selectedCurriculum.versionNumber})
                    </p>
                  )}
                </div>
              </div>

              {subjectsError && (
                <Alert variant="error">
                  {getCentralAcademicErrorMessage(
                    subjectsErrorObj,
                    'Failed to load official subject assignments.'
                  )}
                </Alert>
              )}

              <form onSubmit={handleAuthorizeSubmit} className="space-y-3">
                <fieldset disabled className="space-y-3 opacity-60">
                <Select
                  label="Official Subject Assignment *"
                  value={selectedSubjectId}
                  disabled={subjectsLoading}
                  options={[
                    {
                      value: '',
                      label: subjectsLoading
                        ? 'Loading official assignments...'
                        : (officialSubjects?.length ?? 0) === 0
                          ? 'No official centrally adopted assignments'
                          : 'Select Official Subject Assignment...',
                    },
                    ...(officialSubjects ?? []).map((s) => ({
                      value: String(s.curriculumSubjectId),
                      label: `${s.semesterName ?? `Sem ${s.semesterNumber ?? ''}`} · ${s.officialSubjectCode ?? s.effectiveCode} — ${s.officialSubjectName ?? s.localSubjectName}`,
                    })),
                  ]}
                  onChange={(e) => handleSubjectChange(e.target.value)}
                />

                {selectedSubject && (
                  <div className="rounded-xl border border-line bg-subtle/40 p-3 text-xs space-y-2">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <span className="font-semibold text-content-primary">
                        {selectedSubject.officialSubjectCode ?? selectedSubject.effectiveCode} —{' '}
                        {selectedSubject.officialSubjectName ?? selectedSubject.localSubjectName}
                      </span>
                      <span className="rounded-full bg-surface px-2 py-0.5 border border-line text-[11px] font-medium text-content-secondary">
                        {UNIT_TYPE_LABELS[selectedSubject.unitType]} ·{' '}
                        {REQUIREMENT_TYPE_LABELS[selectedSubject.requirementType]}
                      </span>
                    </div>
                    {selectedSubject.localSubjectName &&
                      selectedSubject.officialSubjectName &&
                      selectedSubject.localSubjectName !== selectedSubject.officialSubjectName && (
                        <div className="text-content-secondary">
                          Local display name:{' '}
                          <span className="font-medium text-content-primary">
                            {selectedSubject.localSubjectName}
                          </span>
                        </div>
                      )}
                    <div className="grid grid-cols-2 gap-2 pt-1 border-t border-line/60">
                      <div>
                        <span className="text-content-secondary">Official ({DEVIATION_FIELD_LABELS[targetField]}):</span>
                        <div className="font-mono font-semibold text-content-primary">
                          {fieldComparison.official}
                        </div>
                      </div>
                      <div>
                        <span className="text-content-secondary">Current ({DEVIATION_FIELD_LABELS[targetField]}):</span>
                        <div className="font-mono font-semibold text-primary">
                          {fieldComparison.current}
                        </div>
                      </div>
                    </div>
                  </div>
                )}

                <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                  <Select
                    label="Target Field *"
                    value={targetField}
                    options={FIELD_OPTIONS}
                    onChange={(e) => setTargetField(e.target.value as DeviationTargetField)}
                  />
                  <Input
                    label="Authorized Value *"
                    type="number"
                    step="0.01"
                    min={0}
                    placeholder="e.g. 5.00"
                    value={authorizedValue}
                    onChange={(e) => setAuthorizedValue(e.target.value)}
                    required
                  />
                </div>
                <Input
                  label="Reason *"
                  placeholder="e.g. University BOS circular adjustment"
                  value={reason}
                  onChange={(e) => setReason(e.target.value)}
                  maxLength={500}
                  required
                />
                <Input
                  label="Academic Provenance Reference *"
                  placeholder="e.g. OU-BOS-2026-CIR-04"
                  value={provenanceRef}
                  onChange={(e) => setProvenanceRef(e.target.value)}
                  maxLength={255}
                  required
                />
                <Button
                  type="submit"
                  className="w-full"
                  disabled
                  isLoading={authorizeMutation.isPending}
                >
                  <Plus className="mr-1.5 h-4 w-4" />
                  Authorization Retired
                </Button>
                </fieldset>
              </form>
            </Card>

            {/* Step 3: Existing Authorizations for Context */}
            <Card className="lg:col-span-7 overflow-hidden">
              <div className="border-b border-line px-5 py-4 flex items-center justify-between">
                <div>
                  <h2 className="text-sm font-semibold text-content-primary">
                    Authorizations for{' '}
                    {selectedCurriculum
                      ? `${selectedCurriculum.courseCode} · ${selectedCurriculum.versionLabel}`
                      : `Curriculum #${numericCurriculumId}`}
                  </h2>
                  <p className="text-xs text-content-secondary">
                    Authorizations are single-use (ACTIVE → CONSUMED) and bound to exact values.
                  </p>
                </div>
              </div>

              {deviationsLoading ? (
                <div className="py-12 flex justify-center">
                  <LoadingSpinner size="md" />
                </div>
              ) : isError ? (
                <div className="p-5">
                  <ErrorState
                    title="Failed to load deviation authorizations"
                    message={getCentralAcademicErrorMessage(error)}
                    onRetry={() => refetch()}
                  />
                </div>
              ) : !deviations || deviations.length === 0 ? (
                <div className="p-8">
                  <EmptyState
                    title="No deviation authorizations"
                    description="No deviations have been authorized for this college curriculum yet."
                  />
                </div>
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-xs">
                    <thead className="border-b border-line bg-subtle/60 font-semibold uppercase text-content-secondary">
                      <tr>
                        <th className="px-4 py-3">Assignment</th>
                        <th className="px-4 py-3">Field &amp; Value</th>
                        <th className="px-4 py-3">Provenance &amp; Reason</th>
                        <th className="px-4 py-3">Status</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-line">
                      {deviations.map((d) => {
                        const subj = d.curriculumSubjectId
                          ? subjectsById.get(d.curriculumSubjectId)
                          : undefined;
                        return (
                          <tr key={d.id}>
                            <td className="px-4 py-3">
                              {subj ? (
                                <div>
                                  <div className="font-mono font-semibold text-content-primary">
                                    {subj.officialSubjectCode ?? subj.effectiveCode}
                                  </div>
                                  <div className="text-content-secondary">
                                    {subj.officialSubjectName ?? subj.localSubjectName}
                                  </div>
                                </div>
                              ) : (
                                <span className="font-mono font-semibold text-content-primary">
                                  #{d.curriculumSubjectId ?? '—'}
                                </span>
                              )}
                            </td>
                            <td className="px-4 py-3">
                              <div className="font-semibold text-content-primary">
                                {DEVIATION_FIELD_LABELS[d.targetField]}
                              </div>
                              <div className="font-mono text-primary">{d.authorizedValue}</div>
                            </td>
                            <td className="px-4 py-3">
                              <div className="font-semibold text-content-primary">
                                {d.provenanceRef}
                              </div>
                              <div className="text-content-secondary">{d.reason}</div>
                            </td>
                            <td className="px-4 py-3">
                              <StatusBadge
                                variant={
                                  d.status === 'ACTIVE'
                                    ? 'warning'
                                    : d.status === 'CONSUMED'
                                      ? 'success'
                                      : 'neutral'
                                }
                                label={DEVIATION_STATUS_LABELS[d.status]}
                              />
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )}
            </Card>
          </div>
        )}
      </div>
    </PageContainer>
  );
};
