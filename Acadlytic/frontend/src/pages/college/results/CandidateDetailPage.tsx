import React, { useMemo, useState } from 'react';
import { useParams } from 'react-router-dom';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, Input, LoadingSpinner } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import { PreliminaryIssueList } from '@/components/results/PreliminaryIssueList';
import { FeatureUnavailableState, ResultStatusBadge } from '@/components/results/ResultStatusBadge';
import { StagingConfirmModal } from '@/components/results/StagingConfirmModal';
import { useCandidateDetail, useConfirmCandidateMutation, useInvalidateResults } from '@/hooks/useResults';
import { notifyForm } from '@/lib/formNotifications';
import { isApiError } from '@/services/api';
import {
  generateIdempotencyKey,
  isResultFeatureDisabledError,
  resultService,
} from '@/services/resultService';
import { useAuthStore } from '@/stores/authStore';
import type { CandidatePartitionView } from '@/types/results';

export const CandidateDetailPage: React.FC = () => {
  const { candidateId } = useParams();
  const id = candidateId ? Number(candidateId) : undefined;
  const isOwner = useAuthStore((s) => s.user?.role === 'COLLEGE_OWNER');

  const detail = useCandidateDetail(id);
  const inv = useInvalidateResults();
  const confirmMutation = useConfirmCandidateMutation(id ?? 0);

  const [confirmOpen, setConfirmOpen] = useState(false);
  const [selectedPartitions, setSelectedPartitions] = useState<string[]>([]);
  const [idempotencyKey, setIdempotencyKey] = useState(() => generateIdempotencyKey('cand'));
  const [holdReason, setHoldReason] = useState('');
  const [busy, setBusy] = useState(false);

  const candDetail = detail.data;
  const cand = candDetail?.candidate;

  const partitions: CandidatePartitionView[] = useMemo(() => {
    if (!candDetail) return [];
    const confirmedKeys = new Set(
      candDetail.receipts.flatMap((r) =>
        r.partitions.filter((p) => p.outcome === 'CONFIRMED').map((p) => p.partitionKey)
      )
    );
    const keys = Array.from(
      new Set(candDetail.observations.map((o) => o.partitionKey).filter(Boolean))
    );
    if (keys.length === 0) keys.push('DEFAULT');
    return keys.map((key) => {
      const blockingIssue = candDetail.issues.find(
        (i) => i.blockingStaging && (!i.partitionKey || i.partitionKey === key)
      );
      return {
        partitionKey: key,
        eligible: !blockingIssue,
        confirmed: confirmedKeys.has(key),
        blockingReason: blockingIssue?.message ?? null,
      };
    });
  }, [candDetail]);

  if (detail.isLoading) {
    return (
      <PageContainer title="Candidate Review">
        <div className="flex justify-center py-12">
          <LoadingSpinner />
        </div>
      </PageContainer>
    );
  }

  if (isResultFeatureDisabledError(detail.error)) {
    return (
      <PageContainer title="Candidate Review">
        <FeatureUnavailableState />
      </PageContainer>
    );
  }

  if (!candDetail || !cand) {
    return (
      <PageContainer title="Candidate Not Found">
        <Alert variant="warning">Candidate record could not be loaded.</Alert>
      </PageContainer>
    );
  }

  const openConfirmModal = () => {
    const eligible = partitions.filter((p) => p.eligible && !p.confirmed).map((p) => p.partitionKey);
    setSelectedPartitions(eligible);
    setIdempotencyKey(generateIdempotencyKey('cand'));
    setConfirmOpen(true);
  };

  const handleConfirm = async () => {
    if (!cand.currentPreviewDigest) return;
    try {
      const receipt = await confirmMutation.mutateAsync({
        expectedRevision: cand.currentRevision,
        previewDigest: cand.currentPreviewDigest,
        selectedPartitions,
        idempotencyKey,
        expectedVersion: cand.version,
      });
      setConfirmOpen(false);
      await notifyForm(
        'success',
        'Staging confirmation recorded',
        `Rev ${receipt.revisionNumber}: ${receipt.confirmedCount} confirmed, ${receipt.blockedCount} blocked, ${receipt.skippedCount} skipped.`
      );
    } catch (err) {
      await notifyForm('error', 'Confirmation failed', isApiError(err) ? err.message : 'Error');
    }
  };

  const handleHoldToggle = async () => {
    if (!holdReason.trim()) {
      await notifyForm('error', 'Reason required', 'Provide an audit reason for hold action.');
      return;
    }
    setBusy(true);
    try {
      const activeHold = candDetail.source.activeHold;
      await resultService.manageEvidenceHold(cand.sourceId, {
        action: activeHold?.active ? 'RELEASE' : 'PLACE',
        reason: holdReason.trim(),
        holdId: activeHold?.id ?? null,
        expectedVersion: activeHold?.version ?? null,
      });
      setHoldReason('');
      inv.candidates(cand.id);
      await notifyForm('success', 'Evidence hold updated', 'Retention hold state saved.');
    } catch (err) {
      await notifyForm('error', 'Hold action failed', isApiError(err) ? err.message : 'Error');
    } finally {
      setBusy(false);
    }
  };

  return (
    <PageContainer
      title={`Candidate #${cand.id}`}
      subtitle={`Origin: ${cand.sourceKind} · Revision ${cand.currentRevision} · Policy v${cand.policyVersionId ?? 'Unresolved'}`}
      breadcrumbs={[
        { label: 'Result Management', href: '/college/results' },
        { label: 'Drafts & Staged Results', href: '/college/results/drafts' },
        { label: `Candidate #${cand.id}` },
      ]}
      actions={
        <div className="flex gap-2">
          {cand.sourceKind === 'SPREADSHEET' && (
            <Button
              variant="secondary"
              size="sm"
              onClick={() =>
                void resultService.downloadSourceFile(
                  cand.sourceId,
                  candDetail.source.originalFilename ?? `source-${cand.sourceId}`
                )
              }
            >
              Download Source
            </Button>
          )}
          {cand.lifecycleState !== 'CONFIRMED' &&
            cand.lifecycleState !== 'DISCARDED' &&
            cand.currentPreviewDigest && (
              <Button variant="primary" size="sm" onClick={openConfirmModal}>
                Confirm Eligible Partitions
              </Button>
            )}
        </div>
      }
    >
      <div className="space-y-6">
        <Card>
          <CardHeader
            title="Provenance & Retention"
            action={<ResultStatusBadge status={cand.lifecycleState} />}
          />
          <CardBody className="grid grid-cols-1 gap-4 sm:grid-cols-3 text-sm">
            <div>
              <div className="text-xs text-content-secondary">Provisional Key / Enrollment</div>
              <div className="font-mono font-medium">
                {cand.provisionalKey ?? `Enrollment #${cand.enrollmentId ?? 'Unresolved'}`}
              </div>
            </div>
            <div>
              <div className="text-xs text-content-secondary">Source Digest</div>
              <div className="font-mono text-xs truncate">
                {candDetail.source.fileDigest ?? 'Manual Origin'}
              </div>
            </div>
            <div>
              <div className="text-xs text-content-secondary">Retention</div>
              <div>
                {candDetail.source.retentionClass ?? 'Standard'}
                {candDetail.source.holdActive || candDetail.source.activeHold?.active
                  ? ' · PROTECTED BY HOLD'
                  : ''}
              </div>
            </div>
          </CardBody>
        </Card>

        {isOwner && (
          <Card>
            <CardHeader title="Evidence Hold Control (Owner Only)" />
            <CardBody className="flex flex-wrap items-end gap-3">
              <div className="flex-1 min-w-[240px]">
                <Input
                  label="Hold / Release Audit Reason"
                  value={holdReason}
                  onChange={(e) => setHoldReason(e.target.value)}
                  placeholder="Legal / audit retention justification"
                />
              </div>
              <Button variant="secondary" onClick={handleHoldToggle} isLoading={busy}>
                {candDetail.source.holdActive || candDetail.source.activeHold?.active
                  ? 'Release Evidence Hold'
                  : 'Place Evidence Hold'}
              </Button>
            </CardBody>
          </Card>
        )}

        <Card>
          <CardHeader title={`Observations (${candDetail.observations.length})`} />
          <CardBody>
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-line text-xs">
                <thead>
                  <tr className="text-left font-semibold text-content-secondary">
                    <th className="py-2 pr-3">Scope</th>
                    <th className="py-2 pr-3">Target</th>
                    <th className="py-2 pr-3">Raw Token</th>
                    <th className="py-2 pr-3">State</th>
                    <th className="py-2 pr-3">Normalized Value</th>
                    <th className="py-2">Coordinate</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {candDetail.observations.map((obs, idx) => (
                    <tr key={obs.id ?? idx}>
                      <td className="py-2 pr-3">{obs.scopeKind}</td>
                      <td className="py-2 pr-3 font-medium">
                        {obs.subjectCode ?? obs.metricCode ?? '—'}
                        {obs.componentCode ? ` / ${obs.componentCode}` : ''}
                      </td>
                      <td className="py-2 pr-3 font-mono">{obs.rawToken ?? '—'}</td>
                      <td className="py-2 pr-3">
                        <ResultStatusBadge status="INFO" label={obs.valueState} />
                      </td>
                      <td className="py-2 pr-3 font-mono">
                        {obs.numericValue ?? obs.gradeCode ?? obs.exceptionalStatus ?? '—'}
                      </td>
                      <td className="py-2 text-content-secondary">{obs.sourceCoordinate ?? 'Manual'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </CardBody>
        </Card>

        <Card>
          <CardHeader title="Preliminary Issues" />
          <CardBody>
            <PreliminaryIssueList issues={candDetail.issues} />
          </CardBody>
        </Card>

        <Card>
          <CardHeader title={`Confirmation Receipts (${candDetail.receipts.length})`} />
          <CardBody className="space-y-2">
            {candDetail.receipts.length ? (
              candDetail.receipts.map((r, idx) => (
                <div key={`${r.idempotencyKey}-${idx}`} className="rounded-lg border border-line p-3 text-xs">
                  <div className="flex justify-between font-semibold">
                    <span>Receipt (Rev {r.revisionNumber})</span>
                    <span>{new Date(r.confirmedAt).toLocaleString()}</span>
                  </div>
                  <div className="mt-1 text-content-secondary">
                    Confirmed: {r.confirmedCount} · Blocked: {r.blockedCount} · Skipped: {r.skippedCount}
                  </div>
                </div>
              ))
            ) : (
              <p className="text-sm text-content-secondary">No confirmation receipts recorded yet.</p>
            )}
          </CardBody>
        </Card>
      </div>

      <StagingConfirmModal
        isOpen={confirmOpen}
        onClose={() => setConfirmOpen(false)}
        title={`Confirm Candidate #${cand.id}`}
        partitions={partitions}
        selectedPartitions={selectedPartitions}
        onTogglePartition={(key) => {
          setSelectedPartitions((prev) =>
            prev.includes(key) ? prev.filter((k) => k !== key) : [...prev, key]
          );
          setIdempotencyKey(generateIdempotencyKey('cand'));
        }}
        idempotencyKey={idempotencyKey}
        busy={confirmMutation.isPending}
        onConfirm={handleConfirm}
      />
    </PageContainer>
  );
};
