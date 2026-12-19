import React, { useMemo, useState } from 'react';
import { useParams } from 'react-router-dom';
import Swal from 'sweetalert2';
import { PageContainer } from '@/components/layout/PageContainer';
import { Button, Input, LoadingSpinner, Select } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import { FeatureUnavailableState } from '@/components/results/ResultStatusBadge';
import { useCandidateDetail } from '@/hooks/useResults';
import {
  useAcknowledgeWarning,
  useApplyIndividualCorrection,
  usePartitionReadiness,
  usePartitionValidationHistory,
  useRequestManualRevalidation,
  useRevokeWarningAcknowledgment,
} from '@/hooks/useResultValidation';
import { isApiError } from '@/services/api';
import { generateIdempotencyKey, isResultFeatureDisabledError } from '@/services/resultService';
import type {
  CorrectionOperation,
  EffectiveObservationView,
  MetricCode,
  ObservationScope,
  ValidationIssueView,
  WarningAcknowledgmentView,
} from '@/types/resultValidation';
import { readinessBadgeClass } from './ValidationDashboardPage';
import { severityBadgeClass } from './ValidationQueuePage';

export const CandidateValidationDetailPage: React.FC = () => {
  const { candidateId: rawCandId, partitionKey: rawPartKey } = useParams();
  const candidateId = Number(rawCandId || 0);
  const partitionKey = decodeURIComponent(rawPartKey || 'DEFAULT');

  const candQuery = useCandidateDetail(candidateId);
  const readinessQuery = usePartitionReadiness(candidateId, partitionKey);
  const historyQuery = usePartitionValidationHistory(candidateId, partitionKey);

  const applyCorrection = useApplyIndividualCorrection(candidateId);
  const ackWarning = useAcknowledgeWarning(candidateId);
  const revokeAck = useRevokeWarningAcknowledgment(candidateId);
  const revalidate = useRequestManualRevalidation();

  const [activeTab, setActiveTab] = useState<'issues' | 'effective' | 'history' | 'readiness'>('issues');

  // Individual & Mapping Correction Workspace state (preserved on 409)
  const [operation, setOperation] = useState<CorrectionOperation>('REPLACE');
  const [selectedObs, setSelectedObs] = useState<EffectiveObservationView | null>(null);
  const [obsScope, setObsScope] = useState<ObservationScope>('COMPONENT');
  const [subjectCode, setSubjectCode] = useState('');
  const [componentCode, setComponentCode] = useState('');
  const [curriculumSubjectId, setCurriculumSubjectId] = useState('');
  const [metricCode, setMetricCode] = useState<MetricCode>('MARKS');
  const [rawToken, setRawToken] = useState('');
  const [normalizedDecimal, setNormalizedDecimal] = useState('');
  const [normalizedMaxDecimal, setNormalizedMaxDecimal] = useState('');
  const [gradeCode, setGradeCode] = useState('');
  const [exceptionalStatus, setExceptionalStatus] = useState('');
  const [reason, setReason] = useState('');
  const [corrIdemKey, setCorrIdemKey] = useState(() => generateIdempotencyKey('corr'));

  // Warning Acknowledgment state (preserved on 409)
  const [ackTarget, setAckTarget] = useState<ValidationIssueView | null>(null);
  const [ackReason, setAckReason] = useState('');
  const [ackIdemKey, setAckIdemKey] = useState(() => generateIdempotencyKey('ack'));

  const ackMap = useMemo(() => {
    const m = new Map<string, WarningAcknowledgmentView>();
    for (const a of historyQuery.data?.acknowledgments ?? []) {
      if (a.status === 'ACTIVE') {
        m.set(a.warningFingerprint, a);
      }
    }
    return m;
  }, [historyQuery.data]);

  if (candQuery.isLoading || readinessQuery.isLoading || historyQuery.isLoading) {
    return (
      <PageContainer title="Candidate Validation Detail">
        <div className="flex justify-center py-12">
          <LoadingSpinner />
        </div>
      </PageContainer>
    );
  }

  if (
    isResultFeatureDisabledError(candQuery.error) ||
    (!candQuery.isSuccess && isResultFeatureDisabledError(readinessQuery.error))
  ) {
    return (
      <PageContainer title="Candidate Validation Detail">
        <FeatureUnavailableState />
      </PageContainer>
    );
  }

  if (readinessQuery.isError || historyQuery.isError) {
    return (
      <PageContainer title={`Candidate C-${candidateId} · ${partitionKey}`}>
        <Card>
          <CardHeader title="Partition Ineligible for Validation" />
          <CardBody>
            <p className="text-sm text-rose-800">
              Only individually CONFIRMED partitions are eligible for validation, correction, warning acknowledgment, or revalidation. Unconfirmed, blocked, or skipped partitions remain ineligible.
            </p>
          </CardBody>
        </Card>
      </PageContainer>
    );
  }

  const cand = candQuery.data?.candidate;
  const readinessDetail = readinessQuery.data;
  const history = historyQuery.data;
  const effectiveObs = history?.effectiveObservations ?? [];
  const originalObs = (candQuery.data?.observations ?? []).filter(
    (o) => o.partitionKey === partitionKey
  );

  const selectForCorrection = (obs: EffectiveObservationView, op: CorrectionOperation) => {
    setSelectedObs(obs);
    setOperation(op);
    setObsScope(obs.scope);
    setSubjectCode(obs.subjectCode ?? '');
    setComponentCode(obs.componentCode ?? '');
    setCurriculumSubjectId(obs.curriculumSubjectId ? String(obs.curriculumSubjectId) : '');
    setMetricCode(obs.metricCode ?? 'MARKS');
    setRawToken(obs.rawToken ?? '');
    setNormalizedDecimal(obs.normalizedDecimal ?? '');
    setNormalizedMaxDecimal(obs.normalizedMaxDecimal ?? '');
    setGradeCode(obs.gradeCode ?? '');
    setExceptionalStatus(obs.exceptionalStatus ?? '');
    setCorrIdemKey(generateIdempotencyKey('corr'));
    setActiveTab('effective');
  };

  const handleSubmitCorrection = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!cand || !readinessDetail) return;
    if (!reason.trim()) {
      await Swal.fire({
        icon: 'warning',
        title: 'Reason required',
        text: 'Enter a non-blank audit reason for this correction.',
      });
      return;
    }

    try {
      const res = await applyCorrection.mutateAsync({
        partitionKey,
        expectedCandidateRevision: readinessDetail.confirmedRevision,
        expectedCorrectionRevision: readinessDetail.currentCorrectionRevision,
        expectedCandidateVersion: cand.version,
        idempotencyKey: corrIdemKey,
        reason: reason.trim(),
        operation,
        originalObservationId: selectedObs?.originalObservationId ?? undefined,
        priorCorrectionEntryId: selectedObs?.activeCorrectionEntryId ?? undefined,
        effectiveObservationKey: selectedObs?.effectiveObservationKey ?? undefined,
        observationScope: obsScope,
        curriculumSubjectId: curriculumSubjectId.trim()
          ? Number(curriculumSubjectId)
          : undefined,
        subjectCode: subjectCode.trim() || undefined,
        componentCode: componentCode.trim() || undefined,
        metricCode,
        rawToken: rawToken || undefined,
        normalizedDecimal: normalizedDecimal.trim() || undefined,
        normalizedMaxDecimal: normalizedMaxDecimal.trim() || undefined,
        gradeCode: gradeCode.trim() || undefined,
        exceptionalStatus: exceptionalStatus.trim() || undefined,
      });
      await Swal.fire({
        icon: 'success',
        title: 'Correction applied',
        text: `Correction Revision ${res.revision.correctionRevision} recorded and revalidation queued.`,
      });
      setReason('');
      setCorrIdemKey(generateIdempotencyKey('corr'));
    } catch (err: unknown) {
      // Preserve unsaved inputs on 409 stale concurrency
      const isStale = isApiError(err) && err.status === 409;
      await Swal.fire({
        icon: isStale ? 'warning' : 'error',
        title: isStale ? 'Stale revision / conflict (inputs preserved)' : 'Correction rejected',
        text: err instanceof Error ? err.message : 'Unable to apply correction.',
      });
    }
  };

  const handleAcknowledge = async () => {
    if (!ackTarget?.warningFingerprint || !readinessDetail?.latestRun) return;
    if (!ackReason.trim()) {
      await Swal.fire({ icon: 'warning', title: 'Reason required', text: 'Enter an acknowledgment reason.' });
      return;
    }
    try {
      await ackWarning.mutateAsync({
        partitionKey,
        warningFingerprint: ackTarget.warningFingerprint,
        validationRunId: readinessDetail.latestRun.id,
        idempotencyKey: ackIdemKey,
        reason: ackReason.trim(),
      });
      await Swal.fire({
        icon: 'success',
        title: 'Warning acknowledged',
        text: 'Acknowledgment saved and revalidation enqueued.',
      });
      setAckTarget(null);
      setAckReason('');
      setAckIdemKey(generateIdempotencyKey('ack'));
    } catch (err: unknown) {
      const isStale = isApiError(err) && err.status === 409;
      await Swal.fire({
        icon: isStale ? 'warning' : 'error',
        title: isStale ? 'Stale run or conflict (input preserved)' : 'Acknowledgment failed',
        text: err instanceof Error ? err.message : 'Unable to acknowledge warning.',
      });
    }
  };

  const handleRevokeAck = async (ack: WarningAcknowledgmentView) => {
    const { value: revReason } = await Swal.fire({
      title: 'Revoke Warning Acknowledgment',
      input: 'text',
      inputLabel: 'Mandatory revocation reason',
      showCancelButton: true,
      inputValidator: (v) => (!v || !v.trim() ? 'Revocation reason is required.' : null),
    });
    if (!revReason) return;
    try {
      await revokeAck.mutateAsync({
        ackId: ack.id,
        command: {
          partitionKey,
          warningFingerprint: ack.warningFingerprint,
          expectedVersion: ack.version,
          idempotencyKey: generateIdempotencyKey('rev'),
          reason: revReason.trim(),
        },
      });
      await Swal.fire({
        icon: 'success',
        title: 'Acknowledgment revoked',
        text: 'Readiness marked STALE and revalidation enqueued.',
      });
    } catch (err: unknown) {
      await Swal.fire({
        icon: 'error',
        title: 'Revocation failed',
        text: err instanceof Error ? err.message : 'Unable to revoke acknowledgment.',
      });
    }
  };

  const handleRevalidate = async () => {
    if (!readinessDetail) return;
    try {
      await revalidate.mutateAsync({
        candidateId,
        partitionKey,
        command: {
          expectedCandidateRevision: readinessDetail.confirmedRevision,
          expectedCorrectionRevision: readinessDetail.currentCorrectionRevision,
          idempotencyKey: generateIdempotencyKey('reval'),
        },
      });
      await Swal.fire({
        icon: 'success',
        title: 'Revalidation enqueued',
        text: 'Outbox validation request created.',
      });
    } catch (err: unknown) {
      await Swal.fire({
        icon: 'error',
        title: 'Revalidation failed',
        text: err instanceof Error ? err.message : 'Unable to enqueue revalidation.',
      });
    }
  };

  return (
    <PageContainer
      title={`Candidate C-${candidateId} · ${partitionKey}`}
      subtitle={`Confirmed Revision ${readinessDetail?.confirmedRevision ?? '—'} · Correction Revision ${readinessDetail?.currentCorrectionRevision ?? 0}`}
      breadcrumbs={[
        { label: 'Result Management', href: '/college/results' },
        { label: 'Validation & Correction', href: '/college/results/validation' },
        { label: `C-${candidateId} · ${partitionKey}` },
      ]}
      actions={
        <Button
          variant="primary"
          onClick={handleRevalidate}
          disabled={revalidate.isPending || !readinessDetail}
        >
          {revalidate.isPending ? 'Enqueuing…' : 'Request Revalidation'}
        </Button>
      }
    >
      <div className="space-y-6">
        <Card>
          <CardHeader title="Immutable Academic & Policy Binding" />
          <CardBody>
            <div className="grid grid-cols-1 gap-4 text-sm sm:grid-cols-3">
              <div>
                <p className="text-xs font-semibold text-content-secondary">Source & Origin</p>
                <p className="mt-1 font-medium text-content-primary">
                  {cand?.sourceKind ?? '—'} · Key: {cand?.provisionalKey ?? '—'}
                </p>
              </div>
              <div>
                <p className="text-xs font-semibold text-content-secondary">Exam & Policy Binding</p>
                <p className="mt-1 font-medium text-content-primary">
                  Exam #{cand?.examContextId ?? '—'} · Release #{cand?.publicationReleaseId ?? '—'} · Policy v{cand?.policyVersionId ?? '—'}
                </p>
              </div>
              <div>
                <p className="text-xs font-semibold text-content-secondary">Readiness State</p>
                <div className="mt-1">
                  <span
                    className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-semibold ${readinessBadgeClass(
                      readinessDetail?.readiness?.readinessState
                    )}`}
                  >
                    {readinessDetail?.readiness?.readinessState ?? 'UNVALIDATED'}
                  </span>
                </div>
              </div>
            </div>
          </CardBody>
        </Card>

        <div className="flex flex-wrap gap-2 border-b border-line pb-2">
          <Button
            size="sm"
            variant={activeTab === 'issues' ? 'primary' : 'secondary'}
            onClick={() => setActiveTab('issues')}
          >
            Issues & Warnings ({(readinessDetail?.unresolvedBlockingIssues.length ?? 0) + (readinessDetail?.unacknowledgedWarnings.length ?? 0)})
          </Button>
          <Button
            size="sm"
            variant={activeTab === 'effective' ? 'primary' : 'secondary'}
            onClick={() => setActiveTab('effective')}
          >
            Effective vs Original & Corrections ({effectiveObs.length})
          </Button>
          <Button
            size="sm"
            variant={activeTab === 'history' ? 'primary' : 'secondary'}
            onClick={() => setActiveTab('history')}
          >
            Revision & Run History
          </Button>
          <Button
            size="sm"
            variant={activeTab === 'readiness' ? 'primary' : 'secondary'}
            onClick={() => setActiveTab('readiness')}
          >
            Readiness Evidence
          </Button>
        </div>

        {activeTab === 'issues' && (
          <div className="space-y-4">
            <Card>
              <CardHeader
                title="Blocking Issues (Non-Bypassable)"
                subtitle="Mandatory integrity rules cannot be acknowledged or waived."
              />
              <CardBody>
                {!readinessDetail?.unresolvedBlockingIssues.length ? (
                  <p className="text-sm text-content-secondary">No unresolved blocking issues.</p>
                ) : (
                  <div className="space-y-2">
                    {readinessDetail.unresolvedBlockingIssues.map((issue) => (
                      <div key={issue.id} className="flex items-center justify-between rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-sm">
                        <div>
                          <span className="font-mono text-xs font-semibold text-rose-800">{issue.issueCode}</span>
                          <span className="ml-2 text-xs text-rose-700">[{issue.affectedScope}]</span>
                          <p className="text-rose-900">{issue.message}</p>
                        </div>
                        <Button
                          size="sm"
                          variant="secondary"
                          onClick={() => setActiveTab('effective')}
                        >
                          Correct Data
                        </Button>
                      </div>
                    ))}
                  </div>
                )}
              </CardBody>
            </Card>

            <Card>
              <CardHeader
                title="Policy-Defined Warnings (UI-87-10)"
                subtitle="Only ACK_REQUIRED warnings may be acknowledged or revoked with mandatory audit reason."
              />
              <CardBody className="space-y-4">
                {!readinessDetail?.unacknowledgedWarnings.length && ackMap.size === 0 ? (
                  <p className="text-sm text-content-secondary">No ACK_REQUIRED warnings on latest run.</p>
                ) : (
                  <>
                    {readinessDetail?.unacknowledgedWarnings.map((w) => (
                      <div key={w.id} className="flex items-center justify-between rounded-lg border border-amber-200 bg-amber-50 px-3 py-2 text-sm">
                        <div>
                          <span className={`inline-flex rounded-full px-2 py-0.5 text-xs font-semibold ${severityBadgeClass(w.severity, w.warningKind)}`}>
                            {w.warningKind ?? w.severity}
                          </span>
                          <span className="ml-2 font-mono text-xs font-semibold">{w.issueCode}</span>
                          <p className="mt-0.5 text-amber-950">{w.message}</p>
                        </div>
                        <Button
                          size="sm"
                          variant="primary"
                          onClick={() => {
                            setAckTarget(w);
                            setAckIdemKey(generateIdempotencyKey('ack'));
                          }}
                        >
                          Acknowledge
                        </Button>
                      </div>
                    ))}

                    {Array.from(ackMap.values()).map((ack) => (
                      <div key={ack.id} className="flex items-center justify-between rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-2 text-sm">
                        <div>
                          <span className="font-semibold text-emerald-800">ACTIVE Acknowledgment</span>
                          <span className="ml-2 font-mono text-xs">{ack.warningFingerprint.slice(0, 12)}…</span>
                          <p className="text-xs text-emerald-900">
                            Reason: {ack.reason} · Actor #{ack.actorUserId} · {ack.createdAt}
                          </p>
                        </div>
                        <Button
                          size="sm"
                          variant="secondary"
                          disabled={revokeAck.isPending}
                          onClick={() => handleRevokeAck(ack)}
                        >
                          Revoke
                        </Button>
                      </div>
                    ))}
                  </>
                )}

                {ackTarget && (
                  <div className="rounded-lg border border-line bg-subtle p-4 space-y-3">
                    <p className="text-sm font-semibold text-content-primary">
                      Acknowledge Warning: {ackTarget.issueCode}
                    </p>
                    <Input
                      value={ackReason}
                      onChange={(e) => setAckReason(e.target.value)}
                      placeholder="Mandatory Dean/Owner approval reason"
                    />
                    <div className="flex gap-2">
                      <Button
                        size="sm"
                        variant="primary"
                        disabled={ackWarning.isPending}
                        onClick={handleAcknowledge}
                      >
                        {ackWarning.isPending ? 'Submitting…' : 'Confirm Acknowledgment'}
                      </Button>
                      <Button size="sm" variant="secondary" onClick={() => setAckTarget(null)}>
                        Cancel
                      </Button>
                    </div>
                  </div>
                )}
              </CardBody>
            </Card>
          </div>
        )}

        {activeTab === 'effective' && (
          <div className="space-y-6">
            <Card>
              <CardHeader
                title="Effective Observations (V21 + V23 Overlays)"
                subtitle="Original V21 rows remain read-only; select an observation to apply REPLACE, MAPPING_CORRECTION, EXCLUDE, or CONFLICT_RECONCILE."
              />
              <CardBody>
                <div className="overflow-x-auto">
                  <table className="min-w-full divide-y divide-line text-sm">
                    <thead className="bg-subtle">
                      <tr>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Effective Key</th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Subject / Component</th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Raw / Normalized</th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Status / Grade</th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Overlay</th>
                        <th className="px-3 py-2 text-right text-xs font-semibold text-content-secondary">Actions</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-line">
                      {effectiveObs.map((obs) => (
                        <tr key={obs.effectiveObservationKey} className={obs.excluded ? 'opacity-60' : undefined}>
                          <td className="px-3 py-2 font-mono text-xs">{obs.effectiveObservationKey}</td>
                          <td className="px-3 py-2">
                            {obs.subjectCode ?? 'AGGREGATE'} {obs.componentCode ? `:${obs.componentCode}` : ''} ({obs.metricCode ?? '—'})
                          </td>
                          <td className="px-3 py-2 font-mono text-xs">
                            {obs.rawToken ?? '(blank)'} → {obs.normalizedDecimal ?? '—'} / {obs.normalizedMaxDecimal ?? '—'}
                          </td>
                          <td className="px-3 py-2 text-xs">
                            {obs.excluded ? 'EXCLUDED' : obs.exceptionalStatus ?? obs.gradeCode ?? 'NUMERIC'}
                          </td>
                          <td className="px-3 py-2 text-xs text-content-secondary">
                            {obs.lastOperation ? `${obs.lastOperation} (Rev ${obs.activeCorrectionRevision})` : 'Original V21'}
                          </td>
                          <td className="px-3 py-2 text-right space-x-2">
                            <button
                              type="button"
                              className="text-xs font-semibold text-primary hover:underline"
                              onClick={() => selectForCorrection(obs, 'REPLACE')}
                            >
                              Replace
                            </button>
                            <button
                              type="button"
                              className="text-xs font-semibold text-content-primary hover:underline"
                              onClick={() => selectForCorrection(obs, 'MAPPING_CORRECTION')}
                            >
                              Remap
                            </button>
                            <button
                              type="button"
                              className="text-xs font-semibold text-rose-700 hover:underline"
                              onClick={() => selectForCorrection(obs, 'EXCLUDE')}
                            >
                              Exclude
                            </button>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </CardBody>
            </Card>

            <Card>
              <CardHeader
                title="Individual & Mapping Correction Workspace (UI-87-04 / UI-87-09)"
                subtitle="Exact decimal strings and optimistic concurrency enforced. Unsaved inputs are preserved on 409 conflicts."
              />
              <CardBody>
                <form onSubmit={handleSubmitCorrection} className="space-y-4">
                  <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
                    <div>
                      <label className="mb-1 block text-xs font-semibold text-content-secondary">Operation</label>
                      <Select
                        value={operation}
                        onChange={(e) => setOperation(e.target.value as CorrectionOperation)}
                        options={[
                          { value: 'REPLACE', label: 'REPLACE' },
                          { value: 'ADD', label: 'ADD' },
                          { value: 'MAPPING_CORRECTION', label: 'MAPPING_CORRECTION' },
                          { value: 'EXCLUDE', label: 'EXCLUDE' },
                          { value: 'CONFLICT_RECONCILE', label: 'CONFLICT_RECONCILE' },
                        ]}
                      />
                    </div>
                    <div>
                      <label className="mb-1 block text-xs font-semibold text-content-secondary">Scope</label>
                      <Select
                        value={obsScope}
                        onChange={(e) => setObsScope(e.target.value as ObservationScope)}
                        options={[
                          { value: 'COMPONENT', label: 'COMPONENT' },
                          { value: 'SUBJECT', label: 'SUBJECT' },
                          { value: 'AGGREGATE', label: 'AGGREGATE' },
                        ]}
                      />
                    </div>
                    <div>
                      <label className="mb-1 block text-xs font-semibold text-content-secondary">Metric Code</label>
                      <Select
                        value={metricCode}
                        onChange={(e) => setMetricCode(e.target.value as MetricCode)}
                        options={[
                          { value: 'MARKS', label: 'MARKS' },
                          { value: 'GRADE', label: 'GRADE' },
                          { value: 'GRADE_POINTS', label: 'GRADE_POINTS' },
                          { value: 'CREDITS', label: 'CREDITS' },
                          { value: 'SGPA', label: 'SGPA' },
                          { value: 'CGPA', label: 'CGPA' },
                          { value: 'PERCENTAGE', label: 'PERCENTAGE' },
                          { value: 'WAM', label: 'WAM' },
                          { value: 'GPA', label: 'GPA' },
                          { value: 'ACADEMIC_OUTCOME', label: 'ACADEMIC_OUTCOME' },
                        ]}
                      />
                    </div>
                    <div>
                      <label className="mb-1 block text-xs font-semibold text-content-secondary">Subject Code</label>
                      <Input value={subjectCode} onChange={(e) => setSubjectCode(e.target.value)} placeholder="e.g. CS301" />
                    </div>
                    <div>
                      <label className="mb-1 block text-xs font-semibold text-content-secondary">Component Code</label>
                      <Input value={componentCode} onChange={(e) => setComponentCode(e.target.value)} placeholder="e.g. EXT" />
                    </div>
                    <div>
                      <label className="mb-1 block text-xs font-semibold text-content-secondary">Curriculum Subject ID</label>
                      <Input value={curriculumSubjectId} onChange={(e) => setCurriculumSubjectId(e.target.value)} placeholder="Numeric ID" />
                    </div>
                    <div>
                      <label className="mb-1 block text-xs font-semibold text-content-secondary">Raw Token (Blank / 0 / AB / WH / NA)</label>
                      <Input value={rawToken} onChange={(e) => setRawToken(e.target.value)} placeholder="e.g. 58 or AB" />
                    </div>
                    <div>
                      <label className="mb-1 block text-xs font-semibold text-content-secondary">Normalized Decimal (Exact String)</label>
                      <Input value={normalizedDecimal} onChange={(e) => setNormalizedDecimal(e.target.value)} placeholder="e.g. 58.00" />
                    </div>
                    <div>
                      <label className="mb-1 block text-xs font-semibold text-content-secondary">Exceptional Status</label>
                      <Select
                        value={exceptionalStatus}
                        onChange={(e) => setExceptionalStatus(e.target.value)}
                        options={[
                          { value: '', label: 'None (Numeric / Grade)' },
                          { value: 'ABSENT', label: 'ABSENT' },
                          { value: 'WITHHELD', label: 'WITHHELD' },
                          { value: 'NOT_APPLICABLE', label: 'NOT_APPLICABLE' },
                        ]}
                      />
                    </div>
                  </div>
                  <div>
                    <label className="mb-1 block text-xs font-semibold text-content-secondary">Mandatory Correction Reason</label>
                    <Input value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Audit reason for correction" />
                  </div>
                  <div className="flex items-center justify-between">
                    <span className="font-mono text-xs text-content-secondary">
                      Idempotency: {corrIdemKey}
                    </span>
                    <Button type="submit" variant="primary" disabled={applyCorrection.isPending}>
                      {applyCorrection.isPending ? 'Applying…' : `Confirm ${operation}`}
                    </Button>
                  </div>
                </form>
              </CardBody>
            </Card>
          </div>
        )}

        {activeTab === 'history' && (
          <div className="space-y-6">
            <Card>
              <CardHeader title="Ordered Correction Revisions (Read-Only · UI-87-11)" />
              <CardBody>
                {!history?.correctionRevisions.length ? (
                  <p className="text-sm text-content-secondary">No correction revisions recorded yet.</p>
                ) : (
                  <div className="overflow-x-auto">
                    <table className="min-w-full divide-y divide-line text-sm">
                      <thead className="bg-subtle">
                        <tr>
                          <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Corr Rev</th>
                          <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Source Kind</th>
                          <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Reason</th>
                          <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Actor / Timestamp</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-line">
                        {history.correctionRevisions.map((r) => (
                          <tr key={r.id}>
                            <td className="px-3 py-2 font-semibold">Rev {r.correctionRevision}</td>
                            <td className="px-3 py-2 text-xs">{r.sourceKind}</td>
                            <td className="px-3 py-2">{r.reason}</td>
                            <td className="px-3 py-2 text-xs text-content-secondary">
                              User #{r.actorUserId} · {r.createdAt}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </CardBody>
            </Card>

            <Card>
              <CardHeader title="Immutable V21 Source Observations (Read-Only)" />
              <CardBody>
                <p className="text-xs text-content-secondary mb-2">
                  Original staging rows ({originalObs.length}) are never overwritten by Phase 08 corrections.
                </p>
              </CardBody>
            </Card>
          </div>
        )}

        {activeTab === 'readiness' && (
          <Card>
            <CardHeader title="Readiness & Digest Evidence" />
            <CardBody className="space-y-3 text-sm">
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div>
                  <p className="text-xs font-semibold text-content-secondary">Validation Digest</p>
                  <p className="font-mono text-xs break-all">{readinessDetail?.readiness?.validationDigest ?? '—'}</p>
                </div>
                <div>
                  <p className="text-xs font-semibold text-content-secondary">Dependency Digest</p>
                  <p className="font-mono text-xs break-all">{readinessDetail?.readiness?.dependencyDigest ?? '—'}</p>
                </div>
              </div>
              <p className="text-xs text-content-secondary">
                Latest Outbox Generation: {readinessDetail?.latestOutboxGeneration ?? 0} · Authoritative calculations execute in Phase 09 only.
              </p>
            </CardBody>
          </Card>
        )}
      </div>
    </PageContainer>
  );
};
