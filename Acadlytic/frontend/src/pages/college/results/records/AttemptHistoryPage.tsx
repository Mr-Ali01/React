import React, { useMemo, useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { Info } from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, LoadingSpinner, Select } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import {
  FeatureUnavailableState,
  ResultStatusBadge,
} from '@/components/results/ResultStatusBadge';
import { useStudentAttemptHistory } from '@/hooks/useResultRecords';
import { isApiError } from '@/services/api';
import { isResultFeatureDisabledError } from '@/services/resultService';

export const AttemptHistoryPage: React.FC = () => {
  const { enrollmentId: rawEnrollmentId } = useParams<{ enrollmentId: string }>();
  const [searchParams] = useSearchParams();
  const enrollmentId = Number(rawEnrollmentId ?? '0');
  const initialSemParam = Number(searchParams.get('semesterId') ?? '0');
  const [semesterFilter, setSemesterFilter] = useState<string>(
    Number.isFinite(initialSemParam) && initialSemParam > 0 ? String(initialSemParam) : ''
  );

  const historyQuery = useStudentAttemptHistory(
    Number.isFinite(enrollmentId) && enrollmentId > 0 ? enrollmentId : 0,
    semesterFilter ? Number(semesterFilter) : undefined
  );

  const availableSemesters = useMemo(() => {
    const map = new Map<number, number>();
    for (const a of historyQuery.data?.attempts ?? []) {
      map.set(a.semesterId, a.semesterNumber);
    }
    return Array.from(map.entries()).sort((a, b) => a[1] - b[1]);
  }, [historyQuery.data?.attempts]);

  if (!Number.isFinite(enrollmentId) || enrollmentId <= 0) {
    return (
      <PageContainer title="Examination Attempt History">
        <Alert variant="error" title="Invalid Enrollment ID">
          <p className="text-sm">The requested enrollment identifier is invalid.</p>
        </Alert>
      </PageContainer>
    );
  }

  if (historyQuery.isLoading) {
    return (
      <PageContainer
        title="Examination Attempt History"
        breadcrumbs={[
          { label: 'Result Records', href: '/college/results/records/students' },
          { label: 'Student Results', href: '/college/results/records/students' },
          { label: 'Attempt History' },
        ]}
      >
        <div className="flex justify-center py-12">
          <LoadingSpinner />
        </div>
      </PageContainer>
    );
  }

  if (isResultFeatureDisabledError(historyQuery.error)) {
    return (
      <PageContainer title="Examination Attempt History">
        <FeatureUnavailableState
          title="Result Records Not Enabled"
          detail="Phase 09 result records endpoints (app.results.records.enabled) are currently disabled."
        />
      </PageContainer>
    );
  }

  if (isApiError(historyQuery.error) && historyQuery.error.status === 403) {
    return (
      <PageContainer title="Examination Attempt History">
        <Alert variant="error" title="Access Denied">
          <p className="text-sm">
            You are not authorized to view this student&apos;s examination attempt history.
          </p>
        </Alert>
      </PageContainer>
    );
  }

  if (historyQuery.isError || !historyQuery.data) {
    return (
      <PageContainer title="Examination Attempt History">
        <Alert variant="error" title="Unable to Load Attempt History">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-sm">
              {historyQuery.error instanceof Error
                ? historyQuery.error.message
                : 'Examination attempt history was not found.'}
            </p>
            <Link to={`/college/results/records/students/${enrollmentId}`}>
              <Button variant="secondary" size="sm">
                Back to Results
              </Button>
            </Link>
          </div>
        </Alert>
      </PageContainer>
    );
  }

  const data = historyQuery.data;
  const effectiveRevisionIds = new Set(
    data.effectiveContributions.map((c) => c.activeRevisionId)
  );

  return (
    <PageContainer
      title="Examination Attempt History"
      subtitle="Preserved regular, supplementary, backlog, and improvement examination sittings, immutable revisions, and effective subject contributions."
      breadcrumbs={[
        { label: 'Result Records', href: '/college/results/records/students' },
        { label: 'Student Results', href: '/college/results/records/students' },
        {
          label: data.fullName,
          href: `/college/results/records/students/${data.enrollmentId}`,
        },
        { label: 'Attempt History' },
      ]}
      actions={
        <Link
          to={`/college/results/records/students/${data.enrollmentId}${
            semesterFilter ? `?semesterId=${semesterFilter}` : ''
          }`}
        >
          <Button variant="secondary">Back to Results</Button>
        </Link>
      }
    >
      {/* Student Identity Header */}
      <Card>
        <CardBody className="grid grid-cols-1 gap-4 text-sm sm:grid-cols-2 lg:grid-cols-4">
          <div>
            <p className="text-xs text-content-secondary">Student</p>
            <p className="font-semibold text-content-primary">{data.fullName}</p>
          </div>
          <div>
            <p className="text-xs text-content-secondary">Hall Ticket</p>
            <p className="font-mono font-semibold text-content-primary">
              {data.hallTicketNumber}
            </p>
          </div>
          <div>
            <p className="text-xs text-content-secondary">Student ID</p>
            <p className="font-mono font-semibold text-content-primary">
              {data.studentCode}
            </p>
          </div>
          <div>
            <label className="mb-1 block text-xs text-content-secondary">
              Filter by Semester
            </label>
            <Select
              aria-label="Filter by Semester"
              value={semesterFilter}
              onChange={(e) => setSemesterFilter(e.target.value)}
              options={[
                { value: '', label: 'All Semesters' },
                ...availableSemesters.map(([id, num]) => ({
                  value: String(id),
                  label: `Semester ${num}`,
                })),
              ]}
            />
          </div>
        </CardBody>
      </Card>

      {/* Persisted Effective Subject Contributions */}
      <Card>
        <CardHeader
          title="Effective Subject Contributions"
          subtitle="Policy-selected effective attempt and revision per canonical subject (DV-08-11)."
        />
        <CardBody className="space-y-4">
          {data.effectiveContributions.length === 0 ? (
            <p className="py-4 text-center text-sm text-content-secondary">
              No persisted effective subject contributions found for this scope.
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
                      Selection Rule
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Active Attempt
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Active Revision
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Outcome
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {data.effectiveContributions.map((c) => (
                    <tr key={c.canonicalCurriculumSubjectId}>
                      <td className="px-3 py-2 font-mono text-xs font-semibold text-content-primary">
                        {c.subjectCode}
                      </td>
                      <td className="px-3 py-2 text-xs text-content-secondary">
                        {c.selectionRule.replace(/_/g, ' ')}
                      </td>
                      <td className="px-3 py-2 font-mono text-xs">
                        Att #{c.activeAttemptId}
                      </td>
                      <td className="px-3 py-2 font-mono text-xs">
                        Rev #{c.activeRevisionId}
                      </td>
                      <td className="px-3 py-2">
                        <ResultStatusBadge status="COMPLETED" label="Effective" />
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          <div className="flex items-start gap-2 rounded-lg border border-sky-500/30 bg-sky-500/10 px-4 py-3 text-xs text-sky-800 dark:text-sky-200">
            <Info className="mt-0.5 h-4 w-4 shrink-0" />
            <div>
              <p className="font-semibold">Selection evidence</p>
              <ul className="mt-1 list-disc pl-4 space-y-0.5">
                <li>Attempt selection is governed by the historically pinned policy rule.</li>
                <li>One canonical subject contribution is retained per semester (DV-08-11).</li>
              </ul>
            </div>
          </div>
        </CardBody>
      </Card>

      {/* Examination Attempts & Immutable Authoritative Revisions */}
      <Card>
        <CardHeader
          title="Attempts & Immutable Revision History"
          subtitle="All preserved examination sittings and their authoritative revisions."
        />
        <CardBody className="space-y-4">
          {data.attempts.length === 0 ? (
            <p className="py-6 text-center text-sm text-content-secondary">
              No examination attempts recorded for this enrollment.
            </p>
          ) : (
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-line text-sm">
                <thead className="bg-subtle">
                  <tr>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Attempt
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Semester / Context
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Revision
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Historical Policy
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Publication / Finality
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Contribution Status
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {data.attempts.flatMap((att) =>
                    att.revisions.map((rev) => {
                      const isSuperseded = rev.finalityState === 'SUPERSEDED';
                      const isCancelled = rev.finalityState === 'CANCELLED';
                      const isEffectiveRev =
                        !isSuperseded &&
                        !isCancelled &&
                        effectiveRevisionIds.has(rev.revisionId);
                      return (
                        <tr key={`${att.attemptId}-${rev.revisionId}`} className="hover:bg-subtle/40">
                          <td className="px-3 py-2.5 text-xs">
                            <p className="font-semibold text-content-primary">
                              {att.examKind} (#{att.attemptNumber})
                            </p>
                            <p className="font-mono text-content-secondary">
                              Att #{att.attemptId}
                            </p>
                          </td>
                          <td className="px-3 py-2.5 text-xs text-content-secondary">
                            Sem {att.semesterNumber} · {att.sessionCode}
                          </td>
                          <td className="px-3 py-2.5 font-mono text-xs">
                            <p className="font-semibold text-content-primary">
                              R{rev.revisionNumber} (#{rev.revisionId})
                            </p>
                            {rev.predecessorRevisionId && (
                              <p className="text-content-secondary">
                                From #{rev.predecessorRevisionId}
                              </p>
                            )}
                          </td>
                          <td className="px-3 py-2.5 text-xs text-content-secondary">
                            <p>{rev.policyName}</p>
                            <p>{rev.processingMode}</p>
                          </td>
                          <td className="px-3 py-2.5">
                            <div className="flex flex-wrap items-center gap-1.5">
                              <ResultStatusBadge status={rev.finalityState} />
                              <ResultStatusBadge status={rev.discrepancyState} />
                            </div>
                          </td>
                          <td className="px-3 py-2.5">
                            {isEffectiveRev ? (
                              <ResultStatusBadge status="COMPLETED" label="Effective" />
                            ) : isSuperseded || isCancelled ? (
                              <ResultStatusBadge status={rev.finalityState} />
                            ) : (
                              <ResultStatusBadge status="DRAFT" label="Historical" />
                            )}
                          </td>
                        </tr>
                      );
                    })
                  )}
                </tbody>
              </table>
            </div>
          )}
        </CardBody>
      </Card>
    </PageContainer>
  );
};
