import React, { useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { Info } from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, LoadingSpinner } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import {
  FeatureUnavailableState,
  ResultStatusBadge,
} from '@/components/results/ResultStatusBadge';
import { useStudentResultDetail } from '@/hooks/useResultRecords';
import { isApiError } from '@/services/api';
import { isResultFeatureDisabledError } from '@/services/resultService';
import type { DecimalText } from '@/types/resultRecords';

function fmtDec(v?: DecimalText | null, fallback = '—'): string {
  return v ? v.text : fallback;
}

export const StudentResultDetailPage: React.FC = () => {
  const { enrollmentId: rawEnrollmentId } = useParams<{ enrollmentId: string }>();
  const [searchParams, setSearchParams] = useSearchParams();
  const enrollmentId = Number(rawEnrollmentId ?? '0');
  const initialSemParam = Number(searchParams.get('semesterId') ?? '0');
  const [selectedSemesterId, setSelectedSemesterId] = useState<number | undefined>(
    Number.isFinite(initialSemParam) && initialSemParam > 0 ? initialSemParam : undefined
  );
  const [activeTab, setActiveTab] = useState<'effective' | 'comparison' | 'lineage'>(
    'effective'
  );

  const detailQuery = useStudentResultDetail(
    Number.isFinite(enrollmentId) && enrollmentId > 0 ? enrollmentId : 0,
    selectedSemesterId
  );

  if (!Number.isFinite(enrollmentId) || enrollmentId <= 0) {
    return (
      <PageContainer title="Student Result Detail">
        <Alert variant="error" title="Invalid Enrollment ID">
          <p className="text-sm">The requested enrollment identifier is invalid.</p>
        </Alert>
      </PageContainer>
    );
  }

  if (detailQuery.isLoading) {
    return (
      <PageContainer
        title="Student Results"
        breadcrumbs={[
          { label: 'Result Records', href: '/college/results/records/students' },
          { label: 'Student Results', href: '/college/results/records/students' },
          { label: `Enrollment #${enrollmentId}` },
        ]}
      >
        <div className="flex justify-center py-12">
          <LoadingSpinner />
        </div>
      </PageContainer>
    );
  }

  if (isResultFeatureDisabledError(detailQuery.error)) {
    return (
      <PageContainer title="Student Results">
        <FeatureUnavailableState
          title="Result Records Not Enabled"
          detail="Phase 09 result records endpoints (app.results.records.enabled) are currently disabled."
        />
      </PageContainer>
    );
  }

  if (isApiError(detailQuery.error) && detailQuery.error.status === 403) {
    return (
      <PageContainer title="Student Results">
        <Alert variant="error" title="Access Denied">
          <p className="text-sm">
            You are not authorized to view this student&apos;s result records.
          </p>
        </Alert>
      </PageContainer>
    );
  }

  if (detailQuery.isError || !detailQuery.data) {
    return (
      <PageContainer
        title="Student Results"
        breadcrumbs={[
          { label: 'Result Records', href: '/college/results/records/students' },
          { label: 'Student Results', href: '/college/results/records/students' },
          { label: `Enrollment #${enrollmentId}` },
        ]}
      >
        <Alert variant="error" title="Unable to Load Student Results">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-sm">
              {detailQuery.error instanceof Error
                ? detailQuery.error.message
                : 'Authoritative student result record was not found.'}
            </p>
            <Link to="/college/results/records/students">
              <Button variant="secondary" size="sm">
                Back to Students
              </Button>
            </Link>
          </div>
        </Alert>
      </PageContainer>
    );
  }

  const detail = detailQuery.data;
  const selectedSem = detail.selectedSemester;
  const activeSemTab = detail.semesters.find(
    (s) => s.semesterId === selectedSem?.semesterId
  );

  const handleSelectSemester = (semId: number) => {
    setSelectedSemesterId(semId);
    setSearchParams({ semesterId: String(semId) });
  };

  return (
    <PageContainer
      title={`Student Results · ${detail.fullName}`}
      subtitle="Read-only authoritative academic result profile bound to historical curriculum and policy versions."
      breadcrumbs={[
        { label: 'Result Records', href: '/college/results/records/students' },
        { label: 'Student Results', href: '/college/results/records/students' },
        { label: detail.fullName },
      ]}
      actions={
        <div className="flex flex-wrap gap-2">
          <Link
            to={`/college/results/records/students/${detail.enrollmentId}/attempts${
              selectedSem ? `?semesterId=${selectedSem.semesterId}` : ''
            }`}
          >
            <Button variant="secondary">Attempt History</Button>
          </Link>
          <Link to="/college/results/records/students">
            <Button variant="secondary">Back to Students</Button>
          </Link>
        </div>
      }
    >
      {/* Student & Enrollment Header */}
      <Card>
        <CardBody className="grid grid-cols-1 gap-4 text-sm sm:grid-cols-2 lg:grid-cols-5">
          <div>
            <p className="text-xs text-content-secondary">Student</p>
            <p className="font-semibold text-content-primary">{detail.fullName}</p>
          </div>
          <div>
            <p className="text-xs text-content-secondary">Hall Ticket</p>
            <p className="font-mono font-semibold text-content-primary">
              {detail.hallTicketNumber}
            </p>
          </div>
          <div>
            <p className="text-xs text-content-secondary">Course</p>
            <p className="font-semibold text-content-primary">
              {detail.courseCode} — {detail.courseName}
            </p>
          </div>
          <div>
            <p className="text-xs text-content-secondary">Batch / Curriculum</p>
            <p className="font-semibold text-content-primary">
              {detail.batchCode} ({detail.curriculumVersionLabel})
            </p>
          </div>
          <div>
            <p className="text-xs text-content-secondary">Student ID</p>
            <p className="font-mono font-semibold text-content-primary">
              {detail.studentCode}
            </p>
          </div>
        </CardBody>
      </Card>

      {/* View Mode Tabs */}
      <div className="flex flex-wrap items-center gap-4 border-b border-line">
        <button
          type="button"
          onClick={() => setActiveTab('effective')}
          className={`border-b-2 pb-2.5 text-sm font-semibold transition ${
            activeTab === 'effective'
              ? 'border-primary text-primary'
              : 'border-transparent text-content-secondary hover:text-content-primary'
          }`}
        >
          Effective Results
        </button>
        <button
          type="button"
          onClick={() => setActiveTab('comparison')}
          className={`border-b-2 pb-2.5 text-sm font-semibold transition ${
            activeTab === 'comparison'
              ? 'border-primary text-primary'
              : 'border-transparent text-content-secondary hover:text-content-primary'
          }`}
        >
          Official / Calculated
        </button>
        <button
          type="button"
          onClick={() => setActiveTab('lineage')}
          className={`border-b-2 pb-2.5 text-sm font-semibold transition ${
            activeTab === 'lineage'
              ? 'border-primary text-primary'
              : 'border-transparent text-content-secondary hover:text-content-primary'
          }`}
        >
          Revision Lineage
        </button>
        <Link
          to={`/college/results/records/students/${detail.enrollmentId}/attempts${
            selectedSem ? `?semesterId=${selectedSem.semesterId}` : ''
          }`}
          className="border-b-2 border-transparent pb-2.5 text-sm font-semibold text-content-secondary hover:text-primary"
        >
          Attempt History
        </Link>
      </div>

      {/* Authoritative Notice */}
      <div className="flex items-center gap-2 rounded-lg border border-sky-500/30 bg-sky-500/10 px-4 py-2.5 text-xs text-sky-800 dark:text-sky-200">
        <Info className="h-4 w-4 shrink-0" />
        <span>
          Values reflect persisted effective authoritative contributions and aggregates. Unconfigured
          metrics are omitted rather than fabricated.
        </span>
      </div>

      {/* Semester Selector Tabs */}
      {detail.semesters.length === 0 ? (
        <Card>
          <CardBody className="py-10 text-center text-sm text-content-secondary">
            No processed semesters are recorded for this enrollment.
          </CardBody>
        </Card>
      ) : (
        <>
          <div className="flex flex-wrap gap-2">
            {detail.semesters.map((sem) => {
              const isSelected = sem.semesterId === selectedSem?.semesterId;
              return (
                <button
                  key={sem.semesterId}
                  type="button"
                  onClick={() => handleSelectSemester(sem.semesterId)}
                  className={`inline-flex items-center gap-2 rounded-lg border px-3.5 py-2 text-xs font-semibold transition ${
                    isSelected
                      ? 'border-primary bg-primary text-white'
                      : 'border-line bg-surface text-content-primary hover:bg-subtle'
                  }`}
                >
                  <span>Semester {sem.semesterNumber}</span>
                  <span className="opacity-80">({sem.finalityState})</span>
                </button>
              );
            })}
          </div>

          {!selectedSem ? (
            <Card>
              <CardBody className="py-8 text-center text-sm text-content-secondary">
                Select a processed semester to inspect authoritative results.
              </CardBody>
            </Card>
          ) : (
            <>
              {/* Policy-Configured Semester & Cumulative Metrics */}
              {(selectedSem.semesterMetrics.length > 0 ||
                selectedSem.cumulativeMetrics.length > 0) && (
                <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
                  {selectedSem.semesterMetrics.map((m) => (
                    <Card key={`sem-${m.metricCode}`}>
                      <CardBody>
                        <div className="flex items-center justify-between gap-2">
                          <p className="text-xs font-medium text-content-secondary">
                            Semester {m.metricCode}
                          </p>
                          <ResultStatusBadge status={m.finalityState} />
                        </div>
                        <p className="mt-2 font-mono text-2xl font-bold text-content-primary">
                          {fmtDec(m.effectiveValue, 'Unresolved')}
                        </p>
                        <p className="mt-1 text-xs text-content-secondary">
                          Coverage: {m.coverageCompleteness}
                        </p>
                      </CardBody>
                    </Card>
                  ))}
                  {selectedSem.cumulativeMetrics.map((m) => (
                    <Card key={`cum-${m.metricCode}`}>
                      <CardBody>
                        <div className="flex items-center justify-between gap-2">
                          <p className="text-xs font-medium text-content-secondary">
                            Cumulative {m.metricCode}
                          </p>
                          <ResultStatusBadge status={m.finalityState} />
                        </div>
                        <p className="mt-2 font-mono text-2xl font-bold text-content-primary">
                          {fmtDec(m.effectiveValue, 'Unresolved')}
                        </p>
                        <p className="mt-1 text-xs text-content-secondary">
                          Coverage: {m.coverageCompleteness}
                        </p>
                      </CardBody>
                    </Card>
                  ))}
                </div>
              )}

              {/* Tab Content */}
              {activeTab === 'effective' && (
                <Card>
                  <CardHeader
                    title={`Subject Results · Semester ${selectedSem.semesterNumber}`}
                    subtitle={
                      activeSemTab
                        ? `Policy: ${activeSemTab.policyName} · Mode: ${activeSemTab.processingMode}`
                        : undefined
                    }
                    action={
                      activeSemTab ? (
                        <ResultStatusBadge status={activeSemTab.finalityState} />
                      ) : undefined
                    }
                  />
                  <CardBody>
                    {selectedSem.subjects.length === 0 ? (
                      <p className="py-6 text-center text-sm text-content-secondary">
                        No effective subject outcomes are available for this semester.
                      </p>
                    ) : (
                      <div className="overflow-x-auto">
                        <table className="min-w-full divide-y divide-line text-sm">
                          <thead className="bg-subtle">
                            <tr>
                              <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                                Subject
                              </th>
                              <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                                Marks / Max
                              </th>
                              <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                                Grade
                              </th>
                              <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                                Grade Points
                              </th>
                              <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                                Credits (Asgn / Earn / Elig)
                              </th>
                              <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                                Outcome
                              </th>
                            </tr>
                          </thead>
                          <tbody className="divide-y divide-line">
                            {selectedSem.subjects.map((s) => (
                              <tr key={s.subjectOutcomeId} className="hover:bg-subtle/40">
                                <td className="px-3 py-2.5">
                                  <p className="font-mono text-xs font-semibold text-content-primary">
                                    {s.subjectCode}
                                  </p>
                                  <p className="text-xs text-content-secondary">
                                    {s.unitType} · {s.requirementType}
                                  </p>
                                </td>
                                <td className="px-3 py-2.5 font-mono text-xs">
                                  {fmtDec(s.effectiveMarks, 'Unresolved')}
                                  {s.maxMarks ? ` / ${s.maxMarks.text}` : ''}
                                </td>
                                <td className="px-3 py-2.5 font-mono text-xs font-semibold">
                                  {s.effectiveGrade ?? '—'}
                                </td>
                                <td className="px-3 py-2.5 font-mono text-xs">
                                  {fmtDec(s.effectiveGradePoints)}
                                </td>
                                <td className="px-3 py-2.5 font-mono text-xs">
                                  {fmtDec(s.effectiveAssignedCredits)} /{' '}
                                  {fmtDec(s.effectiveEarnedCredits)} /{' '}
                                  {fmtDec(s.effectiveEligibleCredits)}
                                </td>
                                <td className="px-3 py-2.5">
                                  <div className="flex flex-wrap items-center gap-1.5">
                                    <ResultStatusBadge
                                      status={s.effectiveOutcome ?? 'PENDING'}
                                      label={s.effectiveOutcome ?? 'Unresolved'}
                                    />
                                    {s.exceptionalStatusCode && (
                                      <ResultStatusBadge status={s.exceptionalStatusCode} />
                                    )}
                                  </div>
                                </td>
                              </tr>
                            ))}
                          </tbody>
                        </table>
                      </div>
                    )}
                  </CardBody>
                </Card>
              )}

              {activeTab === 'comparison' && (
                <Card>
                  <CardHeader
                    title="Official vs Calculated vs Effective Values"
                    subtitle="Categories are preserved independently without silent substitution."
                  />
                  <CardBody>
                    <div className="overflow-x-auto">
                      <table className="min-w-full divide-y divide-line text-sm">
                        <thead className="bg-subtle">
                          <tr>
                            <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                              Subject
                            </th>
                            <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                              Official (Marks / Grade / Outcome)
                            </th>
                            <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                              Calculated (Marks / Grade / Outcome)
                            </th>
                            <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                              Effective (Marks / Grade / Outcome)
                            </th>
                          </tr>
                        </thead>
                        <tbody className="divide-y divide-line">
                          {selectedSem.subjects.map((s) => (
                            <tr key={s.subjectOutcomeId}>
                              <td className="px-3 py-2.5 font-mono text-xs font-semibold">
                                {s.subjectCode}
                              </td>
                              <td className="px-3 py-2.5 font-mono text-xs">
                                {fmtDec(s.officialMarks)} / {s.officialGrade ?? '—'} /{' '}
                                {s.officialOutcome ?? '—'}
                              </td>
                              <td className="px-3 py-2.5 font-mono text-xs">
                                {fmtDec(s.calculatedMarks)} / {s.calculatedGrade ?? '—'} /{' '}
                                {s.calculatedOutcome ?? '—'}
                              </td>
                              <td className="px-3 py-2.5 font-mono text-xs font-semibold">
                                {fmtDec(s.effectiveMarks, 'Unresolved')} /{' '}
                                {s.effectiveGrade ?? '—'} /{' '}
                                {s.effectiveOutcome ?? 'Unresolved'}
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  </CardBody>
                </Card>
              )}

              {activeTab === 'lineage' && (
                <Card>
                  <CardHeader title="Authoritative Revision Lineage" />
                  <CardBody className="grid grid-cols-1 gap-4 text-xs sm:grid-cols-2 lg:grid-cols-4">
                    <div>
                      <p className="text-content-secondary">Examination Context</p>
                      <p className="mt-1 font-semibold text-content-primary">
                        {selectedSem.revisionLineage.sessionCode} (
                        {selectedSem.revisionLineage.examKind})
                      </p>
                    </div>
                    <div>
                      <p className="text-content-secondary">Publication Release</p>
                      <p className="mt-1 font-semibold text-content-primary">
                        {selectedSem.revisionLineage.publicationReleaseCode ?? '—'} (
                        {selectedSem.revisionLineage.coverageKind})
                      </p>
                    </div>
                    <div>
                      <p className="text-content-secondary">Revision</p>
                      <p className="mt-1 font-mono font-semibold text-content-primary">
                        Rev #{selectedSem.revisionLineage.revisionId} (R
                        {selectedSem.revisionLineage.revisionNumber})
                      </p>
                    </div>
                    <div>
                      <p className="text-content-secondary">Predecessor / Recalculation</p>
                      <p className="mt-1 font-mono text-content-primary">
                        Pred:{' '}
                        {selectedSem.revisionLineage.predecessorRevisionId
                          ? `#${selectedSem.revisionLineage.predecessorRevisionId}`
                          : 'None'}{' '}
                        · Recalc:{' '}
                        {selectedSem.revisionLineage.recalculationRunId
                          ? `#${selectedSem.revisionLineage.recalculationRunId}`
                          : 'None'}
                      </p>
                    </div>
                  </CardBody>
                </Card>
              )}

              {/* Bottom Evidence Strip */}
              <Card>
                <CardBody className="grid grid-cols-1 gap-3 text-xs sm:grid-cols-3">
                  <div>
                    <p className="text-content-secondary">Policy</p>
                    <p className="mt-0.5 font-semibold text-content-primary">
                      {activeSemTab
                        ? `${activeSemTab.policyName} (v${activeSemTab.policyVersionId})`
                        : '—'}
                    </p>
                  </div>
                  <div>
                    <p className="text-content-secondary">Publication</p>
                    <p className="mt-0.5 font-semibold text-content-primary">
                      {selectedSem.revisionLineage.coverageKind} (
                      {selectedSem.revisionLineage.publicationReleaseCode ?? '—'})
                    </p>
                  </div>
                  <div>
                    <p className="text-content-secondary">Effective Revision</p>
                    <p className="mt-0.5 font-mono font-semibold text-content-primary">
                      R{selectedSem.revisionLineage.revisionNumber} (#
                      {selectedSem.revisionLineage.revisionId})
                    </p>
                  </div>
                </CardBody>
              </Card>
            </>
          )}
        </>
      )}
    </PageContainer>
  );
};
