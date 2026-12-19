import React from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, CheckCircle2, ClipboardCheck, ListChecks } from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, LoadingSpinner } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import {
  FeatureUnavailableState,
  ResultStatusBadge,
} from '@/components/results/ResultStatusBadge';
import { useProcessingDashboard } from '@/hooks/useResultProcessing';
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

export const ProcessingDashboardPage: React.FC = () => {
  const summary = useProcessingDashboard();

  if (summary.isLoading) {
    return (
      <PageContainer
        title="Result Processing Dashboard"
        breadcrumbs={[
          { label: 'Result Processing', href: '/college/results/processing' },
          { label: 'Dashboard' },
        ]}
      >
        <div className="flex justify-center py-12">
          <LoadingSpinner />
        </div>
      </PageContainer>
    );
  }

  if (isResultFeatureDisabledError(summary.error)) {
    return (
      <PageContainer
        title="Result Processing Dashboard"
        breadcrumbs={[
          { label: 'Result Processing', href: '/college/results/processing' },
          { label: 'Dashboard' },
        ]}
      >
        <FeatureUnavailableState
          title="Result Processing Not Enabled"
          detail="Phase 09 result processing endpoints (app.results.processing.enabled) are currently disabled."
        />
      </PageContainer>
    );
  }

  if (isApiError(summary.error) && summary.error.status === 403) {
    return (
      <PageContainer
        title="Result Processing Dashboard"
        breadcrumbs={[
          { label: 'Result Processing', href: '/college/results/processing' },
          { label: 'Dashboard' },
        ]}
      >
        <Alert variant="error" title="Access Denied">
          <p className="text-sm">
            You are not authorized to access tenant result processing. Only approved College Owners
            and College Administrators may process results.
          </p>
        </Alert>
      </PageContainer>
    );
  }

  if (summary.isError || !summary.data) {
    return (
      <PageContainer
        title="Result Processing Dashboard"
        breadcrumbs={[
          { label: 'Result Processing', href: '/college/results/processing' },
          { label: 'Dashboard' },
        ]}
      >
        <Alert variant="error" title="Unable to Load Processing Dashboard">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-sm">
              {summary.error instanceof Error
                ? summary.error.message
                : 'An unexpected error occurred while loading the processing summary.'}
            </p>
            <Button variant="secondary" size="sm" onClick={() => summary.refetch()}>
              Retry
            </Button>
          </div>
        </Alert>
      </PageContainer>
    );
  }

  const data = summary.data;
  const needsAttentionCount = data.notReadyPartitions + data.stalePartitions;

  return (
    <PageContainer
      title="Result Processing Dashboard"
      subtitle="Monitor processing readiness, active and recent processing requests, and navigate to manual partition selection."
      breadcrumbs={[
        { label: 'Result Processing', href: '/college/results/processing' },
        { label: 'Dashboard' },
      ]}
      actions={
        <Link to="/college/results/processing/queue">
          <Button variant="primary">Open Processing Queue</Button>
        </Link>
      }
    >
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <Card>
          <CardBody>
            <p className="text-xs font-medium uppercase tracking-wide text-content-secondary">
              Ready for Processing
            </p>
            <p className="mt-2 text-3xl font-bold text-emerald-600 dark:text-emerald-400">
              {data.readyPartitions}
            </p>
          </CardBody>
        </Card>

        <Card>
          <CardBody>
            <p className="text-xs font-medium uppercase tracking-wide text-content-secondary">
              Processed
            </p>
            <p className="mt-2 text-3xl font-bold text-emerald-600 dark:text-emerald-400">
              {data.processedPartitions}
            </p>
          </CardBody>
        </Card>

        <Card>
          <CardBody>
            <p className="text-xs font-medium uppercase tracking-wide text-content-secondary">
              Needs Attention
            </p>
            <p className="mt-2 text-3xl font-bold text-rose-600 dark:text-rose-400">
              {needsAttentionCount}
            </p>
            <p className="mt-1 text-xs text-content-secondary">
              Not ready: {data.notReadyPartitions} · Stale: {data.stalePartitions}
            </p>
          </CardBody>
        </Card>

        <Card>
          <CardBody>
            <p className="text-xs font-medium uppercase tracking-wide text-content-secondary">
              Failed Requests
            </p>
            <p className="mt-2 text-3xl font-bold text-amber-600 dark:text-amber-400">
              {data.failedRequests}
            </p>
          </CardBody>
        </Card>
      </div>

      <Card>
        <CardHeader
          title="Recent Processing Requests"
          subtitle="Latest server-recorded processing orchestration requests for this college."
        />
        <CardBody className="space-y-4">
          {data.recentRequests.length === 0 ? (
            <div className="rounded-lg border border-dashed border-line py-8 text-center">
              <ClipboardCheck className="mx-auto h-8 w-8 text-content-secondary opacity-60" />
              <p className="mt-2 text-sm font-medium text-content-primary">
                No processing requests yet
              </p>
              <p className="mt-1 text-xs text-content-secondary">
                Select ready partitions in the Processing Queue to generate a preview and run
                authoritative processing.
              </p>
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-line text-sm">
                <thead className="bg-subtle">
                  <tr>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Request
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Submitted
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Completed
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Idempotency Key
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Status
                    </th>
                    <th className="px-3 py-2 text-right text-xs font-semibold text-content-secondary">
                      Action
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {data.recentRequests.map((req) => (
                    <tr key={req.id} className="hover:bg-subtle/40">
                      <td className="px-3 py-2.5 font-mono text-xs font-semibold text-primary">
                        <Link
                          to={`/college/results/processing/history/${req.id}`}
                          className="hover:underline"
                        >
                          PR-{req.id}
                        </Link>
                      </td>
                      <td className="px-3 py-2.5 text-content-secondary">
                        {formatUtcTimestamp(req.startedAt)}
                      </td>
                      <td className="px-3 py-2.5 text-content-secondary">
                        {req.completedAt ? formatUtcTimestamp(req.completedAt) : 'In progress'}
                      </td>
                      <td className="px-3 py-2.5 font-mono text-xs text-content-secondary">
                        {req.idempotencyKey}
                      </td>
                      <td className="px-3 py-2.5">
                        <ResultStatusBadge status={req.status} />
                      </td>
                      <td className="px-3 py-2.5 text-right">
                        <Link
                          to={`/college/results/processing/history/${req.id}`}
                          className="text-xs font-semibold text-primary hover:underline"
                        >
                          View receipt
                        </Link>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          <div className="grid grid-cols-1 gap-3 border-t border-line pt-4 sm:grid-cols-2">
            <Link
              to="/college/results/validation"
              className="flex items-center justify-between rounded-lg border border-line bg-subtle/40 px-4 py-3 transition hover:border-primary/40 hover:bg-subtle"
            >
              <div className="flex items-center gap-3">
                <ListChecks className="h-5 w-5 text-primary" />
                <div>
                  <p className="text-sm font-semibold text-content-primary">
                    Validation &amp; Correction
                  </p>
                  <p className="text-xs text-content-secondary">
                    Resolve not-ready or stale partitions
                  </p>
                </div>
              </div>
              <ArrowRight className="h-4 w-4 text-content-secondary" />
            </Link>

            <Link
              to="/college/results/processing/queue"
              className="flex items-center justify-between rounded-lg border border-line bg-subtle/40 px-4 py-3 transition hover:border-primary/40 hover:bg-subtle"
            >
              <div className="flex items-center gap-3">
                <CheckCircle2 className="h-5 w-5 text-emerald-600 dark:text-emerald-400" />
                <div>
                  <p className="text-sm font-semibold text-content-primary">Processing Queue</p>
                  <p className="text-xs text-content-secondary">
                    Select ready partitions and preview processing
                  </p>
                </div>
              </div>
              <ArrowRight className="h-4 w-4 text-content-secondary" />
            </Link>
          </div>
        </CardBody>
      </Card>
    </PageContainer>
  );
};
