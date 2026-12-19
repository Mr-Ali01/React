import React, { useMemo, useRef } from 'react';
import { Link, useParams } from 'react-router-dom';
import Swal from 'sweetalert2';
import { Info } from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, LoadingSpinner } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import {
  FeatureUnavailableState,
  ResultStatusBadge,
} from '@/components/results/ResultStatusBadge';
import {
  useProcessingRequestDetail,
  useRetryFailedRequest,
} from '@/hooks/useResultProcessing';
import { isApiError } from '@/services/api';
import { isResultFeatureDisabledError } from '@/services/resultService';
import type { PartitionProcessingOutcome } from '@/types/resultProcessing';

const RETRYABLE_OUTCOMES = new Set<PartitionProcessingOutcome>([
  'FAILED',
  'STALE',
  'BLOCKED',
  'PENDING',
  'SKIPPED',
]);

function formatUtcTimestamp(iso?: string | null): string {
  if (!iso) return '—';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  return d.toLocaleString(undefined, {
    dateStyle: 'medium',
    timeStyle: 'short',
  });
}

export const ProcessingReceiptDetailPage: React.FC = () => {
  const { requestId: rawRequestId } = useParams<{ requestId: string }>();
  const requestId = Number(rawRequestId ?? '0');
  const detailQuery = useProcessingRequestDetail(
    Number.isFinite(requestId) && requestId > 0 ? requestId : 0
  );
  const retryMutation = useRetryFailedRequest();
  const retryInFlightRef = useRef(false);

  const counts = useMemo(() => {
    const outcomes = detailQuery.data?.outcomes ?? [];
    let processed = 0;
    let failedOrBlocked = 0;
    let reviewRequired = 0;
    for (const o of outcomes) {
      if (o.outcome === 'PROCESSED' || o.outcome === 'IDEMPOTENT_REPLAY') {
        processed++;
      } else if (o.outcome === 'DISCREPANCY_REVIEW_REQUIRED') {
        reviewRequired++;
      } else if (RETRYABLE_OUTCOMES.has(o.outcome)) {
        failedOrBlocked++;
      }
    }
    return {
      total: outcomes.length,
      processed,
      failedOrBlocked,
      reviewRequired,
    };
  }, [detailQuery.data?.outcomes]);

  if (!Number.isFinite(requestId) || requestId <= 0) {
    return (
      <PageContainer title="Processing Receipt">
        <Alert variant="error" title="Invalid Request ID">
          <p className="text-sm">The requested processing receipt identifier is invalid.</p>
        </Alert>
      </PageContainer>
    );
  }

  if (detailQuery.isLoading) {
    return (
      <PageContainer
        title={`Processing Receipt · PR-${requestId}`}
        breadcrumbs={[
          { label: 'Result Processing', href: '/college/results/processing' },
          { label: 'Processing History', href: '/college/results/processing/history' },
          { label: `PR-${requestId}` },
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
      <PageContainer
        title={`Processing Receipt · PR-${requestId}`}
        breadcrumbs={[
          { label: 'Result Processing', href: '/college/results/processing' },
          { label: 'Processing History', href: '/college/results/processing/history' },
          { label: `PR-${requestId}` },
        ]}
      >
        <FeatureUnavailableState
          title="Result Processing Not Enabled"
          detail="Phase 09 result processing endpoints (app.results.processing.enabled) are currently disabled."
        />
      </PageContainer>
    );
  }

  if (isApiError(detailQuery.error) && detailQuery.error.status === 403) {
    return (
      <PageContainer title={`Processing Receipt · PR-${requestId}`}>
        <Alert variant="error" title="Access Denied">
          <p className="text-sm">
            You are not authorized to view this processing receipt.
          </p>
        </Alert>
      </PageContainer>
    );
  }

  if (detailQuery.isError || !detailQuery.data) {
    return (
      <PageContainer
        title={`Processing Receipt · PR-${requestId}`}
        breadcrumbs={[
          { label: 'Result Processing', href: '/college/results/processing' },
          { label: 'Processing History', href: '/college/results/processing/history' },
          { label: `PR-${requestId}` },
        ]}
      >
        <Alert variant="error" title="Unable to Load Processing Receipt">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-sm">
              {detailQuery.error instanceof Error
                ? detailQuery.error.message
                : 'Processing request receipt was not found.'}
            </p>
            <Link to="/college/results/processing/history">
              <Button variant="secondary" size="sm">
                Back to History
              </Button>
            </Link>
          </div>
        </Alert>
      </PageContainer>
    );
  }

  const { request, outcomes } = detailQuery.data;
  const isActiveInProgressLease =
    request.status === 'IN_PROGRESS' &&
    (!request.leaseExpiresAt ||
      new Date(request.leaseExpiresAt).getTime() > Date.now());
  const canRetryStatus =
    request.status === 'PARTIAL' ||
    request.status === 'FAILED' ||
    (request.status === 'IN_PROGRESS' && !isActiveInProgressLease);
  const hasRetryable =
    canRetryStatus &&
    outcomes.some((o) => RETRYABLE_OUTCOMES.has(o.outcome));

  const handleRetryFailed = async () => {
    if (!hasRetryable || retryMutation.isPending || retryInFlightRef.current) return;
    const prompt = await Swal.fire({
      icon: 'question',
      title: `Retry Failed Scope for PR-${request.id}?`,
      text: 'Only backend-authorized failed or uncompleted partitions from this approved request will be retried. Committed partitions will not be processed again.',
      showCancelButton: true,
      confirmButtonText: 'Retry Failed Partitions',
      cancelButtonText: 'Cancel',
    });
    if (!prompt.isConfirmed) return;

    retryInFlightRef.current = true;
    try {
      const updated = await retryMutation.mutateAsync(request.id);
      await detailQuery.refetch();
      await Swal.fire({
        icon: updated.request.status === 'FAILED' ? 'error' : 'success',
        title: `Retry Finished · ${updated.request.status}`,
        text: `Request PR-${updated.request.id} now has status ${updated.request.status}.`,
      });
    } catch (err: unknown) {
      await Swal.fire({
        icon: 'error',
        title: 'Retry Failed',
        text:
          err instanceof Error
            ? err.message
            : 'Unable to retry failed partitions for this request.',
      });
    } finally {
      retryInFlightRef.current = false;
    }
  };

  return (
    <PageContainer
      title={`Processing Receipt · PR-${request.id}`}
      subtitle="Immutable request receipt, server-defined dependency group outcomes, and authorized failed-scope retry."
      breadcrumbs={[
        { label: 'Result Processing', href: '/college/results/processing' },
        { label: 'Processing History', href: '/college/results/processing/history' },
        { label: `PR-${request.id}` },
      ]}
      actions={
        <Link to="/college/results/processing/history">
          <Button variant="secondary">Back to History</Button>
        </Link>
      }
    >
      {/* Summary Strip */}
      <div className="grid grid-cols-1 gap-3 rounded-lg border border-line bg-surface p-4 sm:grid-cols-2 lg:grid-cols-5">
        <div>
          <p className="text-xs font-medium text-content-secondary">Selected Partitions</p>
          <p className="mt-1 text-2xl font-bold text-content-primary">{counts.total}</p>
        </div>
        <div>
          <p className="text-xs font-medium text-content-secondary">Processed</p>
          <p className="mt-1 text-2xl font-bold text-emerald-600 dark:text-emerald-400">
            {counts.processed}
          </p>
        </div>
        <div>
          <p className="text-xs font-medium text-content-secondary">Failed / Blocked</p>
          <p className="mt-1 text-2xl font-bold text-rose-600 dark:text-rose-400">
            {counts.failedOrBlocked}
          </p>
        </div>
        <div>
          <p className="text-xs font-medium text-content-secondary">Submitted</p>
          <p className="mt-1 text-sm font-semibold text-content-primary">
            {formatUtcTimestamp(request.startedAt)}
          </p>
        </div>
        <div>
          <p className="text-xs font-medium text-content-secondary">Request Status</p>
          <div className="mt-1">
            <ResultStatusBadge status={request.status} />
          </div>
        </div>
      </div>

      {/* Retry Action Bar (No partition-selection checkboxes per backend contract) */}
      {hasRetryable && (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-line bg-surface px-4 py-3">
          <div className="flex items-center gap-2 text-sm text-content-secondary">
            <Info className="h-4 w-4 shrink-0 text-primary" />
            <span>
              Committed partitions will not be processed again. Retry executes only the
              backend-authorized failed scope.
            </span>
          </div>
          <Button
            variant="primary"
            onClick={handleRetryFailed}
            disabled={retryMutation.isPending}
          >
            {retryMutation.isPending ? 'Retrying…' : 'Retry Failed Partitions'}
          </Button>
        </div>
      )}

      {/* Request Audit & Digest Evidence */}
      <Card>
        <CardHeader title="Request Evidence & Digests" />
        <CardBody className="grid grid-cols-1 gap-3 text-xs sm:grid-cols-2 lg:grid-cols-3">
          <div>
            <p className="text-content-secondary">Idempotency Key</p>
            <p className="mt-0.5 font-mono text-content-primary">{request.idempotencyKey}</p>
          </div>
          <div>
            <p className="text-content-secondary">Claim Generation / Version</p>
            <p className="mt-0.5 font-mono text-content-primary">
              Gen {request.claimGeneration} · v{request.version}
            </p>
          </div>
          <div>
            <p className="text-content-secondary">Completed At</p>
            <p className="mt-0.5 text-content-primary">
              {request.completedAt ? formatUtcTimestamp(request.completedAt) : 'In progress'}
            </p>
          </div>
          <div>
            <p className="text-content-secondary">Preview Digest</p>
            <p className="mt-0.5 truncate font-mono text-content-primary">
              {request.previewDigest}
            </p>
          </div>
          <div>
            <p className="text-content-secondary">Dependency Digest</p>
            <p className="mt-0.5 truncate font-mono text-content-primary">
              {request.dependencyDigest}
            </p>
          </div>
          <div>
            <p className="text-content-secondary">Payload Digest</p>
            <p className="mt-0.5 truncate font-mono text-content-primary">
              {request.requestPayloadDigest}
            </p>
          </div>
        </CardBody>
      </Card>

      {/* Partition & Dependency Group Outcomes */}
      <Card>
        <CardHeader
          title="Partition & Dependency Group Outcomes"
          subtitle="Server-recorded per-partition execution status and failure diagnostics."
        />
        <CardBody>
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-line text-sm">
              <thead className="bg-subtle">
                <tr>
                  <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                    Candidate / Partition
                  </th>
                  <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                    Dependency Group
                  </th>
                  <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                    Revisions
                  </th>
                  <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                    Outcome
                  </th>
                  <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                    Attempt / Revision
                  </th>
                  <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                    Reason / Diagnostics
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-line">
                {outcomes.map((o) => (
                  <tr key={o.id} className="hover:bg-subtle/40">
                    <td className="px-3 py-2.5 font-mono text-xs font-medium text-content-primary">
                      C-{o.candidateId} · {o.partitionKey}
                    </td>
                    <td className="px-3 py-2.5 font-mono text-xs text-content-secondary">
                      {o.dependencyGroupKey}
                    </td>
                    <td className="px-3 py-2.5 font-mono text-xs text-content-secondary">
                      Cand {o.candidateRevision} · Corr {o.correctionRevision}
                    </td>
                    <td className="px-3 py-2.5">
                      <ResultStatusBadge status={o.outcome} />
                    </td>
                    <td className="px-3 py-2.5 font-mono text-xs text-content-secondary">
                      {o.attemptId ? `Att #${o.attemptId}` : '—'}
                      {o.resultRevisionId ? ` · Rev #${o.resultRevisionId}` : ''}
                    </td>
                    <td className="px-3 py-2.5 text-xs text-content-secondary">
                      {[o.errorCode, o.message].filter(Boolean).join(': ') || '—'}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </CardBody>
      </Card>
    </PageContainer>
  );
};
