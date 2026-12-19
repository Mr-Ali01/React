import React, { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import Swal from 'sweetalert2';
import { PageContainer } from '@/components/layout/PageContainer';
import { Button, Input, LoadingSpinner, Select } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import { FeatureUnavailableState } from '@/components/results/ResultStatusBadge';
import {
  useDiscoverUnvalidated,
  useReadinessQueue,
  useRequestManualRevalidation,
  useRetryFailedOutbox,
  useValidationOutbox,
} from '@/hooks/useResultValidation';
import { generateIdempotencyKey, isResultFeatureDisabledError } from '@/services/resultService';
import type {
  ReadinessQueueRowView,
  ReadinessState,
  ValidationOutboxStatus,
} from '@/types/resultValidation';
import { readinessBadgeClass } from './ValidationDashboardPage';

export const ProcessingReadinessQueuePage: React.FC = () => {
  const [searchParams] = useSearchParams();
  const initialState = (searchParams.get('state') as ReadinessState) || '';
  const [tab, setTab] = useState<'readiness' | 'outbox'>('readiness');
  const [stateFilter, setStateFilter] = useState<string>(initialState);
  const [search, setSearch] = useState('');
  const [outboxStatus, setOutboxStatus] = useState<string>('FAILED');
  const [page, setPage] = useState(0);

  const readiness = useReadinessQueue({
    readinessState: (stateFilter || undefined) as ReadinessState | undefined,
    search: search.trim() || undefined,
    page,
    size: 20,
  });
  const outbox = useValidationOutbox({
    status: (outboxStatus || undefined) as ValidationOutboxStatus | undefined,
    page,
    size: 20,
  });

  const revalidate = useRequestManualRevalidation();
  const retryOutbox = useRetryFailedOutbox();
  const discover = useDiscoverUnvalidated();

  if (isResultFeatureDisabledError(readiness.error)) {
    return (
      <PageContainer title="Processing Readiness Queue">
        <FeatureUnavailableState />
      </PageContainer>
    );
  }

  const handleRevalidate = async (row: ReadinessQueueRowView) => {
    try {
      await revalidate.mutateAsync({
        candidateId: row.candidateId,
        partitionKey: row.partitionKey,
        command: {
          expectedCandidateRevision: row.confirmedRevision,
          expectedCorrectionRevision: row.currentCorrectionRevision,
          idempotencyKey: generateIdempotencyKey('reval'),
        },
      });
      await Swal.fire({
        icon: 'success',
        title: 'Revalidation queued',
        text: `Enqueued validation request for C-${row.candidateId} · ${row.partitionKey}.`,
      });
    } catch (err: unknown) {
      await Swal.fire({
        icon: 'error',
        title: 'Revalidation failed',
        text: err instanceof Error ? err.message : 'Unable to enqueue revalidation.',
      });
    }
  };

  const handleRetryOutbox = async (outboxId: number) => {
    try {
      await retryOutbox.mutateAsync(outboxId);
      await Swal.fire({
        icon: 'success',
        title: 'Retry enqueued',
        text: `Outbox job #${outboxId} was re-enqueued for validation.`,
      });
    } catch (err: unknown) {
      await Swal.fire({
        icon: 'error',
        title: 'Retry failed',
        text: err instanceof Error ? err.message : 'Unable to retry outbox job.',
      });
    }
  };

  const handleDiscover = async () => {
    try {
      const res = await discover.mutateAsync(20);
      await Swal.fire({
        icon: 'success',
        title: 'Discovery complete',
        text: `Discovered ${res.discoveredCount} confirmed partition(s); enqueued ${res.enqueuedCount}.`,
      });
    } catch (err: unknown) {
      await Swal.fire({
        icon: 'error',
        title: 'Discovery failed',
        text: err instanceof Error ? err.message : 'Unable to discover partitions.',
      });
    }
  };

  return (
    <PageContainer
      title="Processing Readiness Queue"
      subtitle="Inspect independent partition readiness and validation outbox execution. Authoritative Phase 09 calculations are not triggered here."
      breadcrumbs={[
        { label: 'Result Management', href: '/college/results' },
        { label: 'Validation & Correction', href: '/college/results/validation' },
        { label: 'Processing Readiness' },
      ]}
      actions={
        <Button
          variant="secondary"
          onClick={handleDiscover}
          disabled={discover.isPending}
        >
          {discover.isPending ? 'Discovering…' : 'Discover Unvalidated'}
        </Button>
      }
    >
      <div className="space-y-6">
        <div className="rounded-lg border border-blue-200 bg-blue-50 px-4 py-3 text-sm text-blue-900">
          <strong>Phase 08 Readiness Boundary:</strong>{' '}
          <code>READY_FOR_PROCESSING</code> certifies validated effective observations and live dependency digests only. No Phase 09 SGPA/CGPA calculation or promotion controls exist on this screen.
        </div>

        <div className="flex gap-2 border-b border-line pb-2">
          <Button
            variant={tab === 'readiness' ? 'primary' : 'secondary'}
            size="sm"
            onClick={() => {
              setTab('readiness');
              setPage(0);
            }}
          >
            Partition Readiness
          </Button>
          <Button
            variant={tab === 'outbox' ? 'primary' : 'secondary'}
            size="sm"
            onClick={() => {
              setTab('outbox');
              setPage(0);
            }}
          >
            Validation Outbox Jobs
          </Button>
        </div>

        {tab === 'readiness' ? (
          <Card>
            <CardHeader title="Confirmed Partition Readiness" />
            <CardBody className="space-y-4">
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <Select
                  value={stateFilter}
                  onChange={(e) => {
                    setStateFilter(e.target.value);
                    setPage(0);
                  }}
                  options={[
                    { value: '', label: 'All readiness states' },
                    { value: 'READY_FOR_PROCESSING', label: 'READY_FOR_PROCESSING' },
                    { value: 'NOT_READY', label: 'NOT_READY' },
                    { value: 'STALE', label: 'STALE' },
                  ]}
                />
                <Input
                  value={search}
                  onChange={(e) => {
                    setSearch(e.target.value);
                    setPage(0);
                  }}
                  placeholder="Search student, code, partition, or file…"
                />
              </div>

              {readiness.isLoading ? (
                <LoadingSpinner />
              ) : !readiness.data || readiness.data.items.length === 0 ? (
                <p className="py-6 text-center text-sm text-content-secondary">
                  No confirmed partitions match the selected filters.
                </p>
              ) : (
                <div className="overflow-x-auto">
                  <table className="min-w-full divide-y divide-line text-sm">
                    <thead className="bg-subtle">
                      <tr>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Candidate / Partition</th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Context / Policy</th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Revisions</th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Blockers / Ack-Warn</th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">State</th>
                        <th className="px-3 py-2 text-right text-xs font-semibold text-content-secondary">Actions</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-line">
                      {readiness.data.items.map((row) => (
                        <tr key={`${row.candidateId}-${row.partitionKey}`}>
                          <td className="px-3 py-2 font-medium text-content-primary">
                            C-{row.candidateId} · {row.partitionKey}
                          </td>
                          <td className="px-3 py-2 text-content-secondary">
                            {[row.examSessionCode, row.policyName].filter(Boolean).join(' · ') || '—'}
                          </td>
                          <td className="px-3 py-2 text-content-secondary">
                            Cand {row.confirmedRevision} · Corr {row.currentCorrectionRevision}
                          </td>
                          <td className="px-3 py-2 text-content-secondary">
                            {row.blockingCount ?? '—'} / {row.ackRequiredWarningCount ?? '—'}
                          </td>
                          <td className="px-3 py-2">
                            <span
                              className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-semibold ${readinessBadgeClass(
                                row.readinessState
                              )}`}
                            >
                              {row.readinessState ?? 'UNVALIDATED'}
                            </span>
                          </td>
                          <td className="px-3 py-2 text-right space-x-3">
                            <button
                              type="button"
                              onClick={() => handleRevalidate(row)}
                              disabled={revalidate.isPending}
                              className="text-xs font-semibold text-primary hover:underline disabled:opacity-50"
                            >
                              Revalidate
                            </button>
                            <Link
                              to={`/college/results/validation/candidates/${row.candidateId}/partitions/${encodeURIComponent(row.partitionKey)}`}
                              className="text-xs font-semibold text-content-primary hover:underline"
                            >
                              Detail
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
        ) : (
          <Card>
            <CardHeader title="Validation Outbox Jobs" />
            <CardBody className="space-y-4">
              <Select
                value={outboxStatus}
                onChange={(e) => {
                  setOutboxStatus(e.target.value);
                  setPage(0);
                }}
                options={[
                  { value: '', label: 'All statuses' },
                  { value: 'FAILED', label: 'FAILED (Retry eligible)' },
                  { value: 'PENDING', label: 'PENDING' },
                  { value: 'PROCESSING', label: 'PROCESSING' },
                  { value: 'COMPLETED', label: 'COMPLETED' },
                  { value: 'SUPERSEDED', label: 'SUPERSEDED' },
                ]}
              />

              {outbox.isLoading ? (
                <LoadingSpinner />
              ) : !outbox.data || outbox.data.items.length === 0 ? (
                <p className="py-6 text-center text-sm text-content-secondary">
                  No outbox jobs match the selected filter.
                </p>
              ) : (
                <div className="overflow-x-auto">
                  <table className="min-w-full divide-y divide-line text-sm">
                    <thead className="bg-subtle">
                      <tr>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Job ID</th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Candidate / Partition</th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Trigger / Gen</th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Status</th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Last Error</th>
                        <th className="px-3 py-2 text-right text-xs font-semibold text-content-secondary">Action</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-line">
                      {outbox.data.items.map((job) => (
                        <tr key={job.id}>
                          <td className="px-3 py-2 font-mono text-xs">#{job.id}</td>
                          <td className="px-3 py-2">
                            C-{job.candidateId} · {job.partitionKey}
                          </td>
                          <td className="px-3 py-2 text-xs text-content-secondary">
                            {job.triggerKind} · Gen {job.requestGeneration}
                          </td>
                          <td className="px-3 py-2 text-xs font-semibold">{job.status}</td>
                          <td className="px-3 py-2 text-xs text-rose-700">
                            {job.lastErrorCode ? `${job.lastErrorCode}: ${job.lastErrorMessage ?? ''}` : '—'}
                          </td>
                          <td className="px-3 py-2 text-right">
                            {job.status === 'FAILED' ? (
                              <Button
                                size="sm"
                                variant="secondary"
                                disabled={retryOutbox.isPending}
                                onClick={() => handleRetryOutbox(job.id)}
                              >
                                Retry
                              </Button>
                            ) : (
                              <span className="text-xs text-content-secondary">—</span>
                            )}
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
      </div>
    </PageContainer>
  );
};
