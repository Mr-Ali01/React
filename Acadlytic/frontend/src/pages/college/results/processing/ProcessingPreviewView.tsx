import React, { useMemo, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import Swal from 'sweetalert2';
import { AlertTriangle, CheckCircle2, Info, RefreshCw } from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import { ResultStatusBadge } from '@/components/results/ResultStatusBadge';
import { isApiError } from '@/services/api';
import type {
  ProcessingConfirmCommand,
  ProcessingConfirmResult,
  ProcessingPartitionSelectionItem,
  ProcessingPreviewPartitionView,
  ProcessingPreviewResult,
} from '@/types/resultProcessing';
import type { ReadinessQueueRowView } from '@/types/resultValidation';

export function partitionSelectionKey(candidateId: number, partitionKey: string): string {
  return `${candidateId}::${partitionKey}`;
}

function formatModeLabel(mode?: string | null): string {
  if (!mode) return '—';
  switch (mode) {
    case 'IMPORT_OFFICIAL':
      return 'Import Official';
    case 'CALCULATE_FROM_DATA':
      return 'Calculate from Data';
    case 'IMPORT_AND_VERIFY':
      return 'Import & Verify';
    default:
      return mode.replace(/_/g, ' ');
  }
}

function isStalePreviewError(err: unknown): boolean {
  if (isApiError(err)) {
    const code = (err.errorCode ?? '').toUpperCase();
    const msg = (err.message ?? '').toLowerCase();
    return (
      err.status === 409 ||
      code.includes('STALE') ||
      code.includes('DIGEST') ||
      code.includes('CONFLICT') ||
      msg.includes('stale') ||
      msg.includes('digest') ||
      msg.includes('changed') ||
      msg.includes('refresh')
    );
  }
  if (err instanceof Error) {
    const msg = err.message.toLowerCase();
    return msg.includes('stale') || msg.includes('digest') || msg.includes('changed');
  }
  return false;
}

export interface ProcessingPreviewViewProps {
  preview: ProcessingPreviewResult;
  selectionItems: ProcessingPartitionSelectionItem[];
  selectedRowsByKey: Record<string, ReadinessQueueRowView>;
  idempotencyKey: string;
  isRefreshing: boolean;
  isConfirming: boolean;
  confirmResult: ProcessingConfirmResult | null;
  onBackToQueue: () => void;
  onRefreshPreview: () => Promise<void>;
  onConfirm: (command: ProcessingConfirmCommand) => Promise<ProcessingConfirmResult>;
}

export const ProcessingPreviewView: React.FC<ProcessingPreviewViewProps> = ({
  preview,
  selectionItems,
  selectedRowsByKey,
  idempotencyKey,
  isRefreshing,
  isConfirming,
  confirmResult,
  onBackToQueue,
  onRefreshPreview,
  onConfirm,
}) => {
  const [confirmedChecked, setConfirmedChecked] = useState(false);
  const [staleMessage, setStaleMessage] = useState<string | null>(null);
  const [confirmError, setConfirmError] = useState<string | null>(null);
  const inFlightRef = useRef(false);

  const groupedPartitions = useMemo(() => {
    const groups = new Map<string, ProcessingPreviewPartitionView[]>();
    for (const p of preview.partitions) {
      const key = p.dependencyGroupKey || 'UNGROUPED';
      const arr = groups.get(key) ?? [];
      arr.push(p);
      groups.set(key, arr);
    }
    return Array.from(groups.entries());
  }, [preview.partitions]);

  const distinctModes = useMemo(() => {
    const set = new Set<string>();
    for (const p of preview.partitions) {
      if (p.processingMode) set.add(formatModeLabel(p.processingMode));
    }
    return Array.from(set);
  }, [preview.partitions]);

  const distinctPolicies = useMemo(() => {
    const set = new Set<string>();
    for (const p of preview.partitions) {
      const row = selectedRowsByKey[partitionSelectionKey(p.candidateId, p.partitionKey)];
      if (row?.policyName) set.add(row.policyName);
    }
    return Array.from(set);
  }, [preview.partitions, selectedRowsByKey]);

  const distinctContexts = useMemo(() => {
    const set = new Set<string>();
    for (const p of preview.partitions) {
      const row = selectedRowsByKey[partitionSelectionKey(p.candidateId, p.partitionKey)];
      if (row?.examSessionCode) set.add(row.examSessionCode);
    }
    return Array.from(set);
  }, [preview.partitions, selectedRowsByKey]);

  const blockedPartitions = useMemo(
    () => preview.partitions.filter((p) => !p.eligible),
    [preview.partitions]
  );

  const handleRefresh = async () => {
    setStaleMessage(null);
    setConfirmError(null);
    setConfirmedChecked(false);
    await onRefreshPreview();
  };

  const handleConfirmClick = async () => {
    if (!confirmedChecked || preview.eligibleCount <= 0 || isConfirming || inFlightRef.current) {
      return;
    }

    const prompt = await Swal.fire({
      icon: 'question',
      title: 'Confirm Result Processing?',
      text: `Process ${preview.eligibleCount} eligible partition(s) across ${groupedPartitions.length} server-defined dependency group(s)?`,
      showCancelButton: true,
      confirmButtonText: 'Confirm Processing',
      cancelButtonText: 'Cancel',
    });
    if (!prompt.isConfirmed) {
      return;
    }

    inFlightRef.current = true;
    setConfirmError(null);
    setStaleMessage(null);
    try {
      const res = await onConfirm({
        idempotencyKey,
        previewDigest: preview.previewDigest,
        dependencyDigest: preview.dependencyDigest,
        partitions: selectionItems,
      });
      await Swal.fire({
        icon: res.request.status === 'FAILED' ? 'error' : 'success',
        title:
          res.request.status === 'COMPLETED'
            ? 'Processing Completed'
            : res.request.status === 'PARTIAL'
            ? 'Processing Partially Completed'
            : res.request.status === 'FAILED'
            ? 'Processing Failed'
            : 'Processing Submitted',
        text: `Request PR-${res.request.id} finished with status ${res.request.status}.`,
      });
    } catch (err: unknown) {
      const msg =
        err instanceof Error ? err.message : 'Unable to confirm result processing.';
      if (isStalePreviewError(err)) {
        setConfirmedChecked(false);
        setStaleMessage(
          `${msg} Please refresh the preview and explicitly reconfirm before submitting.`
        );
      } else {
        setConfirmError(msg);
      }
    } finally {
      inFlightRef.current = false;
    }
  };

  return (
    <PageContainer
      title="Processing Preview"
      subtitle="Review server-defined dependency groups, applicable policies, and blocking conditions before confirming authoritative processing."
      breadcrumbs={[
        { label: 'Result Processing', href: '/college/results/processing' },
        { label: 'Processing Queue', href: '/college/results/processing/queue' },
        { label: 'Preview' },
      ]}
      actions={
        <Button variant="secondary" onClick={onBackToQueue} disabled={isConfirming}>
          Back to Queue
        </Button>
      }
    >
      {/* Summary Strip */}
      <div className="grid grid-cols-1 gap-3 rounded-lg border border-line bg-surface p-4 sm:grid-cols-2 lg:grid-cols-4">
        <div>
          <p className="text-xs font-medium text-content-secondary">Selection</p>
          <p className="mt-1 text-sm font-semibold text-content-primary">
            {preview.eligibleCount} eligible · {preview.blockedCount} blocked ·{' '}
            {groupedPartitions.length} dependency group(s)
          </p>
        </div>
        <div>
          <p className="text-xs font-medium text-content-secondary">Policy</p>
          <p className="mt-1 text-sm font-semibold text-content-primary">
            {distinctPolicies.length > 0 ? distinctPolicies.join(', ') : 'Server-pinned'}
          </p>
        </div>
        <div>
          <p className="text-xs font-medium text-content-secondary">Processing Mode</p>
          <p className="mt-1 text-sm font-semibold text-content-primary">
            {distinctModes.length > 0 ? distinctModes.join(', ') : '—'}
          </p>
        </div>
        <div>
          <p className="text-xs font-medium text-content-secondary">Exam Context</p>
          <p className="mt-1 text-sm font-semibold text-content-primary">
            {distinctContexts.length > 0 ? distinctContexts.join(', ') : 'Selected Scope'}
          </p>
        </div>
      </div>

      {/* Preview-Only Banner */}
      {!confirmResult && (
        <div className="flex items-center gap-2 rounded-lg border border-sky-500/30 bg-sky-500/10 px-4 py-3 text-sm text-sky-800 dark:text-sky-200">
          <Info className="h-4 w-4 shrink-0" />
          <span>Preview only — no academic results have been written.</span>
        </div>
      )}

      {/* Stale Preview Rejection Banner */}
      {staleMessage && (
        <Alert variant="warning" title="Preview Is Stale — Reconfirmation Required">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-sm">{staleMessage}</p>
            <Button
              variant="secondary"
              size="sm"
              onClick={handleRefresh}
              disabled={isRefreshing}
            >
              <RefreshCw className="mr-1.5 h-3.5 w-3.5" />
              {isRefreshing ? 'Refreshing…' : 'Refresh Preview'}
            </Button>
          </div>
        </Alert>
      )}

      {confirmError && (
        <Alert variant="error" title="Processing Confirmation Error">
          <p className="text-sm">{confirmError}</p>
        </Alert>
      )}

      {/* Groups & Partitions */}
      <Card>
        <CardHeader
          title="Groups & Partitions"
          subtitle="Server-defined dependency groups cannot be modified client-side."
        />
        <CardBody>
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-line text-sm">
              <thead className="bg-subtle">
                <tr>
                  <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                    Group
                  </th>
                  <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                    Student / Code
                  </th>
                  <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                    Candidate / Partition
                  </th>
                  <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                    Mode
                  </th>
                  <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                    Subjects / Discrepancies
                  </th>
                  <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                    Status
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-line">
                {groupedPartitions.map(([groupKey, items]) =>
                  items.map((item, idx) => {
                    const row =
                      selectedRowsByKey[
                        partitionSelectionKey(item.candidateId, item.partitionKey)
                      ];
                    return (
                      <tr
                        key={`${groupKey}-${item.candidateId}-${item.partitionKey}`}
                        className="hover:bg-subtle/40"
                      >
                        <td className="px-3 py-2.5 align-top">
                          {idx === 0 ? (
                            <div>
                              <p className="font-mono text-xs font-semibold text-content-primary">
                                {groupKey}
                              </p>
                              <p className="text-xs text-content-secondary">Server-defined</p>
                            </div>
                          ) : (
                            <span className="text-xs text-content-secondary">↳ same group</span>
                          )}
                        </td>
                        <td className="px-3 py-2.5">
                          <p className="font-medium text-content-primary">
                            {row?.studentName ?? '—'}
                          </p>
                          <p className="font-mono text-xs text-content-secondary">
                            {row?.studentCode ?? '—'}
                          </p>
                        </td>
                        <td className="px-3 py-2.5 font-mono text-xs text-content-primary">
                          C-{item.candidateId} · {item.partitionKey}
                        </td>
                        <td className="px-3 py-2.5 text-content-secondary">
                          {formatModeLabel(item.processingMode)}
                        </td>
                        <td className="px-3 py-2.5 text-content-secondary">
                          {item.subjectCount} subj · {item.discrepancyCount} disc
                        </td>
                        <td className="px-3 py-2.5">
                          {item.eligible ? (
                            <ResultStatusBadge status="READY_FOR_PROCESSING" label="Eligible" />
                          ) : (
                            <div className="space-y-1">
                              <ResultStatusBadge status="BLOCKED" label="Blocked" />
                              {(item.blockCode || item.blockReason) && (
                                <p className="text-xs text-rose-600 dark:text-rose-400">
                                  {[item.blockCode, item.blockReason].filter(Boolean).join(': ')}
                                </p>
                              )}
                            </div>
                          )}
                        </td>
                      </tr>
                    );
                  })
                )}
              </tbody>
            </table>
          </div>
        </CardBody>
      </Card>

      {/* Policy & Validation Evidence + Blocking Issues */}
      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        <Card>
          <CardHeader title="Policy & Validation Evidence" />
          <CardBody className="space-y-2 text-sm">
            <div className="flex justify-between gap-4">
              <span className="text-content-secondary">Preview Digest</span>
              <span className="truncate font-mono text-xs text-content-primary">
                {preview.previewDigest}
              </span>
            </div>
            <div className="flex justify-between gap-4">
              <span className="text-content-secondary">Dependency Digest</span>
              <span className="truncate font-mono text-xs text-content-primary">
                {preview.dependencyDigest}
              </span>
            </div>
            <div className="flex justify-between gap-4">
              <span className="text-content-secondary">Idempotency Key</span>
              <span className="truncate font-mono text-xs text-content-primary">
                {idempotencyKey}
              </span>
            </div>
          </CardBody>
        </Card>

        <Card>
          <CardHeader title="Blocking Issues" />
          <CardBody>
            {blockedPartitions.length === 0 ? (
              <div className="flex items-center gap-2 text-sm font-medium text-emerald-600 dark:text-emerald-400">
                <CheckCircle2 className="h-4 w-4" />
                <span>No blocking issues.</span>
              </div>
            ) : (
              <ul className="space-y-2 text-sm">
                {blockedPartitions.map((b) => (
                  <li
                    key={`${b.candidateId}-${b.partitionKey}`}
                    className="flex items-start gap-2 rounded-md border border-rose-500/30 bg-rose-500/5 p-2.5 text-xs"
                  >
                    <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-rose-500" />
                    <div>
                      <p className="font-semibold text-content-primary">
                        C-{b.candidateId} · {b.partitionKey} ({b.blockCode ?? 'BLOCKED'})
                      </p>
                      <p className="text-content-secondary">
                        {b.blockReason ?? 'Partition is blocked by backend eligibility rules.'}
                      </p>
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </CardBody>
        </Card>
      </div>

      {/* Confirmation Outcome (shown after confirm succeeds) */}
      {confirmResult ? (
        <Card>
          <CardHeader
            title={`Confirmation Outcome · PR-${confirmResult.request.id}`}
            subtitle={
              confirmResult.idempotentReplay
                ? 'Returned existing idempotent processing outcome.'
                : 'Authoritative processing request executed.'
            }
            action={<ResultStatusBadge status={confirmResult.request.status} />}
          />
          <CardBody className="space-y-4">
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-line text-sm">
                <thead className="bg-subtle">
                  <tr>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Candidate / Partition
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Group
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Outcome
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Attempt / Revision
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Message
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {confirmResult.outcomes.map((o) => (
                    <tr key={o.id}>
                      <td className="px-3 py-2 font-mono text-xs text-content-primary">
                        C-{o.candidateId} · {o.partitionKey}
                      </td>
                      <td className="px-3 py-2 font-mono text-xs text-content-secondary">
                        {o.dependencyGroupKey}
                      </td>
                      <td className="px-3 py-2">
                        <ResultStatusBadge status={o.outcome} />
                      </td>
                      <td className="px-3 py-2 font-mono text-xs text-content-secondary">
                        {o.attemptId ? `Att #${o.attemptId}` : '—'}
                        {o.resultRevisionId ? ` · Rev #${o.resultRevisionId}` : ''}
                      </td>
                      <td className="px-3 py-2 text-xs text-content-secondary">
                        {o.message ?? o.errorCode ?? '—'}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="flex flex-wrap justify-end gap-2">
              <Button variant="secondary" onClick={onBackToQueue}>
                Back to Queue
              </Button>
              <Link to={`/college/results/processing/history/${confirmResult.request.id}`}>
                <Button variant="secondary">View Receipt</Button>
              </Link>
              <Link to="/college/results/processing">
                <Button variant="primary">Go to Dashboard</Button>
              </Link>
            </div>
          </CardBody>
        </Card>
      ) : (
        /* Explicit Confirmation Bar */
        <Card>
          <CardBody className="space-y-4">
            <label className="flex cursor-pointer items-start gap-3 text-sm text-content-primary">
              <input
                type="checkbox"
                checked={confirmedChecked}
                onChange={(e) => setConfirmedChecked(e.target.checked)}
                disabled={isConfirming || Boolean(staleMessage)}
                className="mt-1 h-4 w-4 rounded border-line text-primary focus:ring-primary"
              />
              <span>
                I have reviewed the selected scope, server-defined dependency groups, and
                applicable historical policies, and I explicitly confirm authoritative processing for{' '}
                <strong>{preview.eligibleCount}</strong> eligible partition(s).
              </span>
            </label>

            <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line pt-4">
              <p className="text-xs text-content-secondary">
                This will process {preview.eligibleCount} eligible partition(s). Blocked partitions
                will not be committed.
              </p>
              <div className="flex flex-wrap gap-2">
                <Button
                  variant="secondary"
                  onClick={onBackToQueue}
                  disabled={isConfirming}
                >
                  Back to Queue
                </Button>
                <Button
                  variant="secondary"
                  onClick={handleRefresh}
                  disabled={isRefreshing || isConfirming}
                >
                  {isRefreshing ? 'Refreshing…' : 'Refresh Preview'}
                </Button>
                <Button
                  variant="primary"
                  onClick={handleConfirmClick}
                  disabled={
                    !confirmedChecked ||
                    preview.eligibleCount <= 0 ||
                    isConfirming ||
                    isRefreshing ||
                    Boolean(staleMessage)
                  }
                >
                  {isConfirming ? 'Confirming…' : 'Confirm Processing'}
                </Button>
              </div>
            </div>
          </CardBody>
        </Card>
      )}
    </PageContainer>
  );
};
