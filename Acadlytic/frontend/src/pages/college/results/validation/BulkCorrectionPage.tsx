import React, { useState } from 'react';
import Swal from 'sweetalert2';
import { PageContainer } from '@/components/layout/PageContainer';
import { Button, Input, LoadingSpinner, Select } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import { FeatureUnavailableState } from '@/components/results/ResultStatusBadge';
import {
  useConfirmBulkCorrections,
  usePreviewBulkCorrections,
  useValidationIssues,
} from '@/hooks/useResultValidation';
import { isApiError } from '@/services/api';
import { generateIdempotencyKey, isResultFeatureDisabledError } from '@/services/resultService';
import type {
  BulkCorrectionConfirmResult,
  BulkCorrectionItem,
  BulkCorrectionPreviewResult,
  CorrectionOperation,
} from '@/types/resultValidation';

interface GridRow {
  selected: boolean;
  candidateId: number;
  partitionKey: string;
  expectedCandidateRevision: string;
  expectedCorrectionRevision: string;
  expectedCandidateVersion: string;
  operation: CorrectionOperation;
  effectiveObservationKey: string;
  subjectCode: string;
  componentCode: string;
  rawToken: string;
  normalizedDecimal: string;
  issueCode: string;
}

export const BulkCorrectionPage: React.FC = () => {
  const issuesQuery = useValidationIssues({ currentOnly: true, page: 0, size: 50 });
  const previewMutation = usePreviewBulkCorrections();
  const confirmMutation = useConfirmBulkCorrections();

  const [rows, setRows] = useState<GridRow[]>([]);
  const [reason, setReason] = useState('');
  const [preview, setPreview] = useState<BulkCorrectionPreviewResult | null>(null);
  const [selectedGroups, setSelectedGroups] = useState<string[]>([]);
  const [confirmResult, setConfirmResult] = useState<BulkCorrectionConfirmResult | null>(null);
  const [idemKey, setIdemKey] = useState(() => generateIdempotencyKey('bulk'));

  if (isResultFeatureDisabledError(issuesQuery.error)) {
    return (
      <PageContainer title="Limited Bulk Correction">
        <FeatureUnavailableState />
      </PageContainer>
    );
  }

  const loadFlaggedRows = () => {
    const flagged = (issuesQuery.data?.items ?? []).slice(0, 100);
    setRows(
      flagged.map((d) => ({
        selected: true,
        candidateId: d.issue.candidateId,
        partitionKey: d.issue.partitionKey,
        expectedCandidateRevision: '1',
        expectedCorrectionRevision: '0',
        expectedCandidateVersion: '1',
        operation: 'REPLACE',
        effectiveObservationKey: d.issue.observationRef ? `OBS:${d.issue.observationRef}` : '',
        subjectCode: d.issue.affectedScope.split(':')[0] || '',
        componentCode: d.issue.affectedScope.split(':')[1] || '',
        rawToken: '',
        normalizedDecimal: '',
        issueCode: d.issue.issueCode,
      }))
    );
    setPreview(null);
    setConfirmResult(null);
  };

  const selectedRows = rows.filter((r) => r.selected);
  const distinctPartitions = new Set(
    selectedRows.map((r) => `${r.candidateId}:${r.partitionKey}`)
  ).size;

  const toBulkItems = (): BulkCorrectionItem[] =>
    selectedRows.map((r) => ({
      candidateId: r.candidateId,
      partitionKey: r.partitionKey,
      expectedCandidateRevision: Number(r.expectedCandidateRevision || 1),
      expectedCorrectionRevision: Number(r.expectedCorrectionRevision || 0),
      expectedCandidateVersion: Number(r.expectedCandidateVersion || 0),
      operation: r.operation,
      effectiveObservationKey: r.effectiveObservationKey || undefined,
      observationScope: r.componentCode ? 'COMPONENT' : 'SUBJECT',
      subjectCode: r.subjectCode || undefined,
      componentCode: r.componentCode || undefined,
      metricCode: 'MARKS',
      rawToken: r.rawToken || undefined,
      normalizedDecimal: r.normalizedDecimal.trim() || undefined,
    }));

  const handlePreview = async () => {
    if (distinctPartitions > 100) {
      await Swal.fire({
        icon: 'warning',
        title: 'Batch limit exceeded',
        text: 'Maximum 100 distinct partitions allowed per bulk correction request.',
      });
      return;
    }
    if (!reason.trim() || selectedRows.length === 0) {
      await Swal.fire({
        icon: 'warning',
        title: 'Incomplete request',
        text: 'Select at least one flagged observation and enter a batch reason.',
      });
      return;
    }
    try {
      const res = await previewMutation.mutateAsync({
        reason: reason.trim(),
        items: toBulkItems(),
      });
      setPreview(res);
      setConfirmResult(null);
      const eligibleGroups = Array.from(
        new Set(res.items.filter((i) => i.eligible).map((i) => i.dependencyGroupKey))
      );
      setSelectedGroups(eligibleGroups);
      setIdemKey(generateIdempotencyKey('bulk'));
    } catch (err: unknown) {
      await Swal.fire({
        icon: 'error',
        title: 'Preview failed',
        text: err instanceof Error ? err.message : 'Unable to preview bulk corrections.',
      });
    }
  };

  const handleConfirm = async () => {
    if (!preview) return;
    try {
      const res = await confirmMutation.mutateAsync({
        previewDigest: preview.previewDigest,
        idempotencyKey: idemKey,
        reason: reason.trim(),
        selectedDependencyGroups: selectedGroups,
        items: toBulkItems(),
      });
      setConfirmResult(res);
      const partial = res.blockedGroups > 0 || res.skippedGroups > 0;
      await Swal.fire({
        icon: partial ? 'warning' : 'success',
        title: partial ? 'Partial bulk correction completed' : 'Bulk correction confirmed',
        text: `Applied: ${res.appliedGroups} · Blocked: ${res.blockedGroups} · Skipped: ${res.skippedGroups}`,
      });
    } catch (err: unknown) {
      const isStale = isApiError(err) && err.status === 409;
      await Swal.fire({
        icon: isStale ? 'warning' : 'error',
        title: isStale ? 'Stale preview (grid preserved)' : 'Confirmation failed',
        text: err instanceof Error ? err.message : 'Unable to confirm bulk corrections.',
      });
    }
  };

  return (
    <PageContainer
      title="Limited Bulk Correction Grid & Review"
      subtitle="Bounded inline correction for flagged observations only (maximum 100 partitions per request)."
      breadcrumbs={[
        { label: 'Result Management', href: '/college/results' },
        { label: 'Validation & Correction', href: '/college/results/validation' },
        { label: 'Bulk Correction' },
      ]}
      actions={
        <Button variant="secondary" onClick={loadFlaggedRows} disabled={issuesQuery.isLoading}>
          Load Flagged Observations
        </Button>
      }
    >
      <div className="space-y-6">
        <div className="rounded-lg border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
          <strong>Bounded Grid ({distinctPartitions} / 100 partitions):</strong>{' '}
          Unrestricted spreadsheet editing is disabled. Server dependency groups determine atomic commit vs partial-success boundaries.
        </div>

        <Card>
          <CardHeader title="Flagged Observation Grid (UI-87-05)" />
          <CardBody className="space-y-4">
            {issuesQuery.isLoading ? (
              <LoadingSpinner />
            ) : rows.length === 0 ? (
              <p className="py-4 text-sm text-content-secondary">
                Click "Load Flagged Observations" to populate eligible flagged items from the Validation Queue.
              </p>
            ) : (
              <div className="overflow-x-auto">
                <table className="min-w-full divide-y divide-line text-sm">
                  <thead className="bg-subtle">
                    <tr>
                      <th className="px-2 py-2 text-left text-xs font-semibold">Sel</th>
                      <th className="px-2 py-2 text-left text-xs font-semibold">Candidate / Partition</th>
                      <th className="px-2 py-2 text-left text-xs font-semibold">Issue</th>
                      <th className="px-2 py-2 text-left text-xs font-semibold">Operation</th>
                      <th className="px-2 py-2 text-left text-xs font-semibold">Proposed Raw / Decimal</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-line">
                    {rows.map((row, idx) => (
                      <tr key={`${row.candidateId}-${row.partitionKey}-${idx}`}>
                        <td className="px-2 py-2">
                          <input
                            type="checkbox"
                            checked={row.selected}
                            onChange={(e) =>
                              setRows((prev) =>
                                prev.map((r, i) => (i === idx ? { ...r, selected: e.target.checked } : r))
                              )
                            }
                          />
                        </td>
                        <td className="px-2 py-2 font-medium">
                          C-{row.candidateId} · {row.partitionKey}
                        </td>
                        <td className="px-2 py-2 font-mono text-xs">{row.issueCode}</td>
                        <td className="px-2 py-2">
                          <Select
                            value={row.operation}
                            onChange={(e) =>
                              setRows((prev) =>
                                prev.map((r, i) =>
                                  i === idx ? { ...r, operation: e.target.value as CorrectionOperation } : r
                                )
                              )
                            }
                            options={[
                              { value: 'REPLACE', label: 'REPLACE' },
                              { value: 'ADD', label: 'ADD' },
                              { value: 'EXCLUDE', label: 'EXCLUDE' },
                            ]}
                          />
                        </td>
                        <td className="px-2 py-2">
                          <Input
                            value={row.normalizedDecimal}
                            onChange={(e) =>
                              setRows((prev) =>
                                prev.map((r, i) =>
                                  i === idx
                                    ? { ...r, rawToken: e.target.value, normalizedDecimal: e.target.value }
                                    : r
                                )
                              )
                            }
                            placeholder="Exact decimal string"
                          />
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}

            <div className="flex flex-col gap-3 sm:flex-row sm:items-end">
              <div className="flex-1">
                <label className="mb-1 block text-xs font-semibold text-content-secondary">
                  Mandatory Batch Reason
                </label>
                <Input
                  value={reason}
                  onChange={(e) => setReason(e.target.value)}
                  placeholder="Scrutiny batch reason"
                />
              </div>
              <Button
                variant="primary"
                disabled={previewMutation.isPending || selectedRows.length === 0}
                onClick={handlePreview}
              >
                {previewMutation.isPending ? 'Previewing…' : 'Preview Dependency Groups'}
              </Button>
            </div>
          </CardBody>
        </Card>

        {preview && (
          <Card>
            <CardHeader
              title="Bulk Correction Review (UI-87-06)"
              subtitle={`Preview Digest: ${preview.previewDigest.slice(0, 16)}… · Eligible Groups: ${preview.eligibleGroupCount} · Blocked Groups: ${preview.blockedGroupCount}`}
            />
            <CardBody className="space-y-4">
              <div className="overflow-x-auto">
                <table className="min-w-full divide-y divide-line text-sm">
                  <thead className="bg-subtle">
                    <tr>
                      <th className="px-3 py-2 text-left text-xs font-semibold">Group</th>
                      <th className="px-3 py-2 text-left text-xs font-semibold">Candidate / Partition</th>
                      <th className="px-3 py-2 text-left text-xs font-semibold">Target</th>
                      <th className="px-3 py-2 text-left text-xs font-semibold">Status</th>
                      <th className="px-3 py-2 text-left text-xs font-semibold">Message</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-line">
                    {preview.items.map((item) => (
                      <tr key={item.index}>
                        <td className="px-3 py-2 font-mono text-xs">{item.dependencyGroupKey}</td>
                        <td className="px-3 py-2">C-{item.candidateId} · {item.partitionKey}</td>
                        <td className="px-3 py-2 font-mono text-xs">{item.targetKey}</td>
                        <td className="px-3 py-2 text-xs font-semibold">
                          {item.eligible ? 'ELIGIBLE' : 'BLOCKED'}
                        </td>
                        <td className="px-3 py-2 text-xs text-content-secondary">{item.message ?? 'Ready'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              <div className="flex justify-end">
                <Button
                  variant="primary"
                  disabled={confirmMutation.isPending || selectedGroups.length === 0}
                  onClick={handleConfirm}
                >
                  {confirmMutation.isPending ? 'Confirming…' : 'Confirm Eligible Groups'}
                </Button>
              </div>
            </CardBody>
          </Card>
        )}

        {confirmResult && (
          <Card>
            <CardHeader
              title="Bulk Confirmation Outcomes"
              subtitle={`Applied: ${confirmResult.appliedGroups} · Blocked: ${confirmResult.blockedGroups} · Skipped: ${confirmResult.skippedGroups}`}
            />
            <CardBody>
              <div className="space-y-2 text-sm">
                {confirmResult.groups.map((g) => (
                  <div key={g.dependencyGroupKey} className="flex justify-between rounded border border-line px-3 py-2">
                    <span className="font-mono text-xs">{g.dependencyGroupKey}</span>
                    <span className="font-semibold">{g.status}</span>
                    <span className="text-xs text-content-secondary">{g.message ?? `Applied ${g.appliedCount}`}</span>
                  </div>
                ))}
              </div>
            </CardBody>
          </Card>
        )}
      </div>
    </PageContainer>
  );
};
