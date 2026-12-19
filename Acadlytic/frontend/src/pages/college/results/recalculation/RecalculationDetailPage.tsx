import React from 'react';
import { Link, useParams } from 'react-router-dom';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, LoadingSpinner } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import {
  FeatureUnavailableState,
  ResultStatusBadge,
} from '@/components/results/ResultStatusBadge';
import { useRecalculationRunDetail } from '@/hooks/useResultRecalculation';
import { isApiError } from '@/services/api';
import { isResultFeatureDisabledError } from '@/services/resultService';

function formatUtcTimestamp(iso?: string | null): string {
  if (!iso) return '—';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  return d.toLocaleString(undefined, {
    dateStyle: 'medium',
    timeStyle: 'short',
  });
}

export const RecalculationDetailPage: React.FC = () => {
  const { runId: rawRunId } = useParams<{ runId: string }>();
  const runId = Number(rawRunId ?? '0');
  const detailQuery = useRecalculationRunDetail(
    Number.isFinite(runId) && runId > 0 ? runId : 0
  );

  if (!Number.isFinite(runId) || runId <= 0) {
    return (
      <PageContainer title="Recalculation Run Detail">
        <Alert variant="error" title="Invalid Run ID">
          <p className="text-sm">The requested recalculation run identifier is invalid.</p>
        </Alert>
      </PageContainer>
    );
  }

  if (detailQuery.isLoading) {
    return (
      <PageContainer
        title={`Recalculation Run Detail · RUN-${runId}`}
        breadcrumbs={[
          { label: 'Historical Recalculation', href: '/college/results/recalculation/intents' },
          { label: 'Recalculation History', href: '/college/results/recalculation/history' },
          { label: `RUN-${runId}` },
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
      <PageContainer title={`Recalculation Run Detail · RUN-${runId}`}>
        <FeatureUnavailableState
          title="Historical Recalculation Not Enabled"
          detail="Phase 09 historical recalculation endpoints (app.results.processing.enabled) are currently disabled."
        />
      </PageContainer>
    );
  }

  if (isApiError(detailQuery.error) && detailQuery.error.status === 403) {
    return (
      <PageContainer title={`Recalculation Run Detail · RUN-${runId}`}>
        <Alert variant="error" title="Access Denied">
          <p className="text-sm">
            You are not authorized to view this recalculation run detail.
          </p>
        </Alert>
      </PageContainer>
    );
  }

  if (detailQuery.isError || !detailQuery.data) {
    return (
      <PageContainer title={`Recalculation Run Detail · RUN-${runId}`}>
        <Alert variant="error" title="Unable to Load Recalculation Run Detail">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-sm">
              {detailQuery.error instanceof Error
                ? detailQuery.error.message
                : 'Recalculation run was not found.'}
            </p>
            <Link to="/college/results/recalculation/history">
              <Button variant="secondary" size="sm">
                Back to History
              </Button>
            </Link>
          </div>
        </Alert>
      </PageContainer>
    );
  }

  const { run, intent, revisions } = detailQuery.data;

  return (
    <PageContainer
      title={`Recalculation Run Detail · RUN-${run.id}`}
      subtitle="Immutable read-only audit record of a historical recalculation run and before/after outcomes."
      breadcrumbs={[
        { label: 'Historical Recalculation', href: '/college/results/recalculation/intents' },
        { label: 'Recalculation History', href: '/college/results/recalculation/history' },
        { label: `RUN-${run.id}` },
      ]}
      actions={
        <div className="flex items-center gap-2">
          <ResultStatusBadge status={run.status} />
          <Link to="/college/results/recalculation/history">
            <Button variant="secondary">Back to History</Button>
          </Link>
        </div>
      }
    >
      {/* Run Summary */}
      <Card>
        <CardHeader title="Run Summary" />
        <CardBody className="grid grid-cols-1 gap-4 text-xs sm:grid-cols-2 lg:grid-cols-4">
          <div>
            <p className="text-content-secondary">Run ID</p>
            <p className="mt-0.5 font-mono font-semibold text-content-primary">
              RUN-{run.id}
            </p>
          </div>
          <div>
            <p className="text-content-secondary">Actor</p>
            <p className="mt-0.5 font-mono font-semibold text-content-primary">
              User #{run.actorUserId}
            </p>
          </div>
          <div>
            <p className="text-content-secondary">Intent Reference</p>
            <p className="mt-0.5 font-mono font-semibold text-content-primary">
              {intent
                ? `INT-${intent.id} (v${intent.priorPolicyVersionId} → v${intent.nextPolicyVersionId})`
                : run.intentId
                ? `INT-${run.intentId}`
                : 'Historical Policy'}
            </p>
          </div>
          <div>
            <p className="text-content-secondary">Timestamp</p>
            <p className="mt-0.5 font-semibold text-content-primary">
              {formatUtcTimestamp(run.confirmedAt ?? run.createdAt)}
            </p>
          </div>
          <div className="sm:col-span-2 lg:col-span-4">
            <p className="text-content-secondary">Mandatory Reason</p>
            <p className="mt-0.5 text-sm font-medium text-content-primary">{run.reason}</p>
          </div>
        </CardBody>
      </Card>

      {/* Failed Run Notice or Before & After Comparison */}
      {run.status === 'FAILED' && revisions.length === 0 ? (
        <Alert variant="error" title="Recalculation Run Failed">
          <p className="text-sm">
            This recalculation run failed and committed zero successor historical revisions.
            Original historical results remain untouched.
          </p>
        </Alert>
      ) : revisions.length === 0 ? (
        <Card>
          <CardBody className="py-8 text-center text-sm text-content-secondary">
            No successor revisions were recorded for this run ({run.status}).
          </CardBody>
        </Card>
      ) : (
        revisions.map((rev) => (
          <div key={rev.newRevisionId} className="space-y-4">
            <Card>
              <CardHeader
                title={`Before & After Comparison · ${rev.fullName} (${rev.hallTicketNumber})`}
                subtitle={`${rev.courseCode} · Semester ${rev.semesterNumber} · Student ${rev.studentCode}`}
                action={<ResultStatusBadge status={rev.finalityState} />}
              />
              <CardBody className="space-y-4">
                {/* Subject Deltas */}
                <div className="overflow-x-auto">
                  <table className="min-w-full divide-y divide-line text-sm">
                    <thead className="bg-subtle">
                      <tr>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                          Subject
                        </th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                          Marks (Before → After)
                        </th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                          Grade (Prior v{rev.priorPolicyVersionId ?? '—'} → Target v
                          {rev.targetPolicyVersionId})
                        </th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                          GP (Before → After)
                        </th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                          Earned Credits
                        </th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-line">
                      {rev.subjectDeltas.map((sd) => (
                        <tr key={sd.canonicalCurriculumSubjectId}>
                          <td className="px-3 py-2 font-mono text-xs font-semibold">
                            {sd.subjectCode}
                          </td>
                          <td className="px-3 py-2 font-mono text-xs">
                            {sd.beforeMarks?.text ?? 'Unavailable'} →{' '}
                            {sd.afterMarks?.text ?? 'Unavailable'}
                          </td>
                          <td className="px-3 py-2 font-mono text-xs">
                            {sd.beforeGrade ?? 'Unavailable'} →{' '}
                            {sd.afterGrade ?? 'Unavailable'}
                          </td>
                          <td className="px-3 py-2 font-mono text-xs">
                            {sd.beforeGradePoints?.text ?? 'Unavailable'} →{' '}
                            {sd.afterGradePoints?.text ?? 'Unavailable'}
                          </td>
                          <td className="px-3 py-2 font-mono text-xs">
                            {sd.beforeEarnedCredits?.text ?? 'Unavailable'} →{' '}
                            {sd.afterEarnedCredits?.text ?? 'Unavailable'}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>

                {/* Semester & Cumulative Aggregate Deltas */}
                {(rev.semesterAggregateDeltas.length > 0 ||
                  rev.cumulativeAggregateDeltas.length > 0) && (
                  <div className="overflow-x-auto">
                    <table className="min-w-full divide-y divide-line text-sm">
                      <thead className="bg-subtle">
                        <tr>
                          <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                            Aggregate Metric
                          </th>
                          <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                            Before
                          </th>
                          <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                            After
                          </th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-line">
                        {rev.semesterAggregateDeltas.map((ad) => (
                          <tr key={`sem-${ad.metricCode}`}>
                            <td className="px-3 py-2 text-xs font-semibold">
                              {ad.metricCode} (Semester {rev.semesterNumber})
                            </td>
                            <td className="px-3 py-2 font-mono text-xs">
                              {ad.beforeValue?.text ?? 'Unavailable'}
                            </td>
                            <td className="px-3 py-2 font-mono text-xs font-semibold">
                              {ad.afterValue?.text ?? 'Unavailable'}
                            </td>
                          </tr>
                        ))}
                        {rev.cumulativeAggregateDeltas.map((cd) => (
                          <tr key={`cum-${cd.metricCode}`}>
                            <td className="px-3 py-2 text-xs font-semibold">
                              {cd.metricCode} (Cumulative)
                            </td>
                            <td className="px-3 py-2 font-mono text-xs">
                              {cd.beforeValue?.text ?? 'Unavailable'}
                            </td>
                            <td className="px-3 py-2 font-mono text-xs font-semibold">
                              {cd.afterValue?.text ?? 'Unavailable'}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </CardBody>
            </Card>

            {/* Immutable Lineage */}
            <Card>
              <CardHeader title="Immutable Lineage" />
              <CardBody className="grid grid-cols-2 gap-4 text-xs sm:grid-cols-3 lg:grid-cols-6">
                <div>
                  <p className="text-content-secondary">Predecessor Result</p>
                  <p className="mt-0.5 font-mono font-semibold">
                    {rev.predecessorRevisionId ? `Rev #${rev.predecessorRevisionId}` : 'None'}
                  </p>
                </div>
                <div>
                  <p className="text-content-secondary">Successor Result</p>
                  <p className="mt-0.5 font-mono font-semibold">Rev #{rev.newRevisionId}</p>
                </div>
                <div>
                  <p className="text-content-secondary">Exam Attempt</p>
                  <p className="mt-0.5 font-mono">Att #{rev.attemptId}</p>
                </div>
                <div>
                  <p className="text-content-secondary">Prior Policy</p>
                  <p className="mt-0.5 font-mono">
                    {rev.priorPolicyVersionId ? `v${rev.priorPolicyVersionId}` : '—'}
                  </p>
                </div>
                <div>
                  <p className="text-content-secondary">Successor Policy</p>
                  <p className="mt-0.5 font-mono">v{rev.targetPolicyVersionId}</p>
                </div>
                <div>
                  <p className="text-content-secondary">Linked Run</p>
                  <p className="mt-0.5 font-mono">RUN-{run.id}</p>
                </div>
              </CardBody>
            </Card>
          </div>
        ))
      )}

      {/* Audit Evidence */}
      <Card>
        <CardHeader title="Audit Evidence" />
        <CardBody className="grid grid-cols-1 gap-3 text-xs sm:grid-cols-2 lg:grid-cols-4">
          <div>
            <p className="text-content-secondary">Idempotency Key</p>
            <p className="mt-0.5 font-mono text-content-primary">{run.idempotencyKey}</p>
          </div>
          <div>
            <p className="text-content-secondary">Impact Digest</p>
            <p className="mt-0.5 truncate font-mono text-content-primary">{run.impactDigest}</p>
          </div>
          <div>
            <p className="text-content-secondary">Confirmation Timestamp</p>
            <p className="mt-0.5 text-content-primary">
              {formatUtcTimestamp(run.confirmedAt)}
            </p>
          </div>
          <div>
            <p className="text-content-secondary">Outcome</p>
            <div className="mt-0.5">
              <ResultStatusBadge status={run.status} />
            </div>
          </div>
        </CardBody>
      </Card>
    </PageContainer>
  );
};
