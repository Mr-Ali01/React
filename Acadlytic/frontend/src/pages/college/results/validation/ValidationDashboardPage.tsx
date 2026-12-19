import React from 'react';
import { Link } from 'react-router-dom';
import Swal from 'sweetalert2';
import { PageContainer } from '@/components/layout/PageContainer';
import { Button, LoadingSpinner } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import { FeatureUnavailableState } from '@/components/results/ResultStatusBadge';
import {
  useDiscoverUnvalidated,
  useReadinessQueue,
  useValidationSummary,
} from '@/hooks/useResultValidation';
import { isResultFeatureDisabledError } from '@/services/resultService';
import type { ReadinessState } from '@/types/resultValidation';

export function readinessBadgeClass(state?: ReadinessState | null): string {
  switch (state) {
    case 'READY_FOR_PROCESSING':
      return 'bg-emerald-100 text-emerald-800';
    case 'NOT_READY':
      return 'bg-rose-100 text-rose-800';
    case 'STALE':
      return 'bg-amber-100 text-amber-800';
    default:
      return 'bg-slate-100 text-slate-700';
  }
}

export const ValidationDashboardPage: React.FC = () => {
  const summary = useValidationSummary();
  const recent = useReadinessQueue({ page: 0, size: 10 });
  const discover = useDiscoverUnvalidated();

  if (summary.isLoading) {
    return (
      <PageContainer title="Validation & Correction">
        <div className="flex justify-center py-12">
          <LoadingSpinner />
        </div>
      </PageContainer>
    );
  }

  if (isResultFeatureDisabledError(summary.error)) {
    return (
      <PageContainer title="Validation & Correction">
        <FeatureUnavailableState />
      </PageContainer>
    );
  }

  const data = summary.data;

  const handleDiscover = async () => {
    try {
      const res = await discover.mutateAsync(20);
      await Swal.fire({
        icon: 'success',
        title: 'Discovery complete',
        text: `Discovered ${res.discoveredCount} confirmed partition(s); enqueued ${res.enqueuedCount} validation request(s).`,
      });
    } catch (err: unknown) {
      await Swal.fire({
        icon: 'error',
        title: 'Discovery failed',
        text: err instanceof Error ? err.message : 'Unable to discover unvalidated partitions.',
      });
    }
  };

  return (
    <PageContainer
      title="Validation Dashboard"
      subtitle="Monitor confirmed staged partitions, blocking issues, policy-defined warning acknowledgments, and Phase 09 readiness."
      breadcrumbs={[
        { label: 'Result Management', href: '/college/results' },
        { label: 'Validation & Correction' },
      ]}
      actions={
        <div className="flex flex-wrap gap-2">
          <Button
            variant="secondary"
            onClick={handleDiscover}
            disabled={discover.isPending}
          >
            {discover.isPending ? 'Discovering…' : 'Discover Unvalidated'}
          </Button>
          <Link to="/college/results/validation/queue">
            <Button variant="primary">Open Validation Queue</Button>
          </Link>
        </div>
      }
    >
      <div className="space-y-6">
        <div
          className={`rounded-lg border px-4 py-3 text-sm ${
            data?.autoWorkerEnabled
              ? 'border-emerald-200 bg-emerald-50 text-emerald-900'
              : 'border-blue-200 bg-blue-50 text-blue-900'
          }`}
        >
          <p className="font-semibold">
            {data?.autoWorkerEnabled
              ? 'Automatic validation worker is enabled'
              : 'Automatic validation worker is disabled by default'}
          </p>
          <p className="mt-0.5 text-xs opacity-90">
            Validation executes asynchronously for confirmed partitions only. Phase 09 authoritative calculations are not triggered from this workspace.
          </p>
        </div>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <Card>
            <CardBody>
              <p className="text-xs font-medium text-content-secondary">Confirmed Partitions</p>
              <p className="mt-1 text-2xl font-bold text-content-primary">
                {data?.confirmedPartitionCount ?? 0}
              </p>
              <p className="mt-1 text-xs text-content-secondary">
                {data?.unvalidatedCount ?? 0} unvalidated
              </p>
            </CardBody>
          </Card>
          <Card>
            <CardBody>
              <p className="text-xs font-medium text-content-secondary">READY_FOR_PROCESSING</p>
              <p className="mt-1 text-2xl font-bold text-emerald-700">
                {data?.readyCount ?? 0}
              </p>
              <Link
                to="/college/results/validation/readiness?state=READY_FOR_PROCESSING"
                className="mt-1 inline-block text-xs font-medium text-primary hover:underline"
              >
                View ready partitions
              </Link>
            </CardBody>
          </Card>
          <Card>
            <CardBody>
              <p className="text-xs font-medium text-content-secondary">NOT_READY (Blocked / Ack)</p>
              <p className="mt-1 text-2xl font-bold text-rose-700">
                {data?.notReadyCount ?? 0}
              </p>
              <Link
                to="/college/results/validation/queue"
                className="mt-1 inline-block text-xs font-medium text-primary hover:underline"
              >
                Resolve issues
              </Link>
            </CardBody>
          </Card>
          <Card>
            <CardBody>
              <p className="text-xs font-medium text-content-secondary">STALE / Outbox</p>
              <p className="mt-1 text-2xl font-bold text-amber-700">
                {data?.staleCount ?? 0}
              </p>
              <p className="mt-1 text-xs text-content-secondary">
                {data?.pendingOutboxCount ?? 0} pending · {data?.failedOutboxCount ?? 0} failed
              </p>
            </CardBody>
          </Card>
        </div>

        <div className="grid grid-cols-1 gap-4 md:grid-cols-3">
          <Card>
            <CardBody className="flex flex-col justify-between gap-3">
              <div>
                <h3 className="text-sm font-semibold text-content-primary">Limited Bulk Correction</h3>
                <p className="mt-1 text-xs text-content-secondary">
                  Correct flagged observations across up to 100 confirmed partitions with server dependency-group preview.
                </p>
              </div>
              <Link to="/college/results/validation/bulk">
                <Button variant="secondary" size="sm">Open Bulk Grid</Button>
              </Link>
            </CardBody>
          </Card>
          <Card>
            <CardBody className="flex flex-col justify-between gap-3">
              <div>
                <h3 className="text-sm font-semibold text-content-primary">Corrected File Reimport</h3>
                <p className="mt-1 text-xs text-content-secondary">
                  Upload a corrected XLSX/CSV and reconcile against effective observations without losing prior exclusions.
                </p>
              </div>
              <Link to="/college/results/validation/reimports">
                <Button variant="secondary" size="sm">Open Reimport Reconciliation</Button>
              </Link>
            </CardBody>
          </Card>
          <Card>
            <CardBody className="flex flex-col justify-between gap-3">
              <div>
                <h3 className="text-sm font-semibold text-content-primary">Processing Readiness Queue</h3>
                <p className="mt-1 text-xs text-content-secondary">
                  Inspect validation digests, dependency digests, and retry failed outbox jobs.
                </p>
              </div>
              <Link to="/college/results/validation/readiness">
                <Button variant="secondary" size="sm">Open Readiness Queue</Button>
              </Link>
            </CardBody>
          </Card>
        </div>

        <Card>
          <CardHeader
            title="Recent Confirmed Partitions"
            subtitle="Confirmed partitions only; unconfirmed drafts remain in Staging."
          />
          <CardBody>
            {recent.isLoading ? (
              <LoadingSpinner />
            ) : !recent.data || recent.data.items.length === 0 ? (
              <p className="py-6 text-center text-sm text-content-secondary">
                No confirmed partitions found yet.
              </p>
            ) : (
              <div className="overflow-x-auto">
                <table className="min-w-full divide-y divide-line text-sm">
                  <thead className="bg-subtle">
                    <tr>
                      <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Candidate / Partition</th>
                      <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Student / Source</th>
                      <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Context / Policy</th>
                      <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Revisions</th>
                      <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Readiness</th>
                      <th className="px-3 py-2 text-right text-xs font-semibold text-content-secondary">Action</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-line">
                    {recent.data.items.map((row) => (
                      <tr key={`${row.candidateId}-${row.partitionKey}`}>
                        <td className="px-3 py-2 font-medium text-content-primary">
                          C-{row.candidateId} · {row.partitionKey}
                        </td>
                        <td className="px-3 py-2 text-content-secondary">
                          {row.studentName ?? 'Batch'} {row.studentCode ? `(${row.studentCode})` : ''} · {row.sourceKind}
                        </td>
                        <td className="px-3 py-2 text-content-secondary">
                          {[row.examSessionCode, row.releaseCode, row.policyName].filter(Boolean).join(' · ') || '—'}
                        </td>
                        <td className="px-3 py-2 text-content-secondary">
                          Cand {row.confirmedRevision} · Corr {row.currentCorrectionRevision}
                        </td>
                        <td className="px-3 py-2">
                          <span className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-semibold ${readinessBadgeClass(row.readinessState)}`}>
                            {row.readinessState ?? 'UNVALIDATED'}
                          </span>
                        </td>
                        <td className="px-3 py-2 text-right">
                          <Link
                            to={`/college/results/validation/candidates/${row.candidateId}/partitions/${encodeURIComponent(row.partitionKey)}`}
                            className="text-xs font-semibold text-primary hover:underline"
                          >
                            Inspect
                          </Link>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </CardBody>
        </Card>
      </div>
    </PageContainer>
  );
};
