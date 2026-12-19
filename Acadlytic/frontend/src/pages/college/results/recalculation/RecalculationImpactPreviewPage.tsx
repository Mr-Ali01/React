import React, { useEffect, useMemo, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import Swal from 'sweetalert2';
import { AlertTriangle, CheckCircle2, Lock } from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, Input, Select } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import {
  FeatureUnavailableState,
  ResultStatusBadge,
} from '@/components/results/ResultStatusBadge';
import {
  useConfirmRecalculation,
  usePreviewRecalculation,
  useRecalculationIntents,
} from '@/hooks/useResultRecalculation';
import { isApiError } from '@/services/api';
import { generateIdempotencyKey, isResultFeatureDisabledError } from '@/services/resultService';
import { useAuthStore } from '@/stores/authStore';
import type {
  RecalculationMode,
  RecalculationPreviewResult,
  RecalculationRunResult,
} from '@/types/resultRecalculation';

function parseAttemptIds(raw: string): number[] {
  const parts = raw
    .split(/[\s,]+/)
    .map((s) => Number(s.trim()))
    .filter((n) => Number.isInteger(n) && n > 0);
  return Array.from(new Set(parts));
}

function isStaleOrConflictError(err: unknown): boolean {
  if (isApiError(err)) {
    const code = (err.errorCode ?? '').toUpperCase();
    const msg = (err.message ?? '').toLowerCase();
    return (
      err.status === 409 ||
      err.status === 422 ||
      code.includes('STALE') ||
      code.includes('DIGEST') ||
      code.includes('CONFLICT') ||
      msg.includes('stale') ||
      msg.includes('digest')
    );
  }
  return false;
}

export const RecalculationImpactPreviewPage: React.FC = () => {
  const isOwner = useAuthStore((s) => s.user?.role === 'COLLEGE_OWNER');
  const [searchParams] = useSearchParams();
  const initialIntentId = searchParams.get('intentId') ?? '';

  const intentsQuery = useRecalculationIntents();
  const previewMutation = usePreviewRecalculation();
  const confirmMutation = useConfirmRecalculation();

  const [intentId, setIntentId] = useState<string>(initialIntentId);
  const [mode, setMode] = useState<RecalculationMode>(
    initialIntentId ? 'AUTHORIZED_POLICY_AMENDMENT' : 'HISTORICAL_POLICY'
  );
  const [targetPolicyVersionId, setTargetPolicyVersionId] = useState<string>('');
  const [attemptIdsInput, setAttemptIdsInput] = useState<string>('');
  const [reason, setReason] = useState<string>('');

  const [previewResult, setPreviewResult] = useState<RecalculationPreviewResult | null>(
    null
  );
  const [idempotencyKey, setIdempotencyKey] = useState<string>(() =>
    generateIdempotencyKey('recalc')
  );
  const [confirmedChecked, setConfirmedChecked] = useState<boolean>(false);
  const [staleMessage, setStaleMessage] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [confirmResult, setConfirmResult] = useState<RecalculationRunResult | null>(null);
  const inFlightRef = useRef(false);

  const deferredIntents = useMemo(
    () => (intentsQuery.data ?? []).filter((i) => i.state === 'DEFERRED'),
    [intentsQuery.data]
  );

  // Pre-fill targetPolicyVersionId when an intent is selected
  useEffect(() => {
    if (!intentId) return;
    const found = (intentsQuery.data ?? []).find((i) => String(i.id) === intentId);
    if (found) {
      setTargetPolicyVersionId(String(found.nextPolicyVersionId));
      setMode('AUTHORIZED_POLICY_AMENDMENT');
    }
  }, [intentId, intentsQuery.data]);

  if (!isOwner) {
    return (
      <PageContainer title="Impact Preview">
        <Alert variant="error" title="Owner Authorization Required">
          <p className="text-sm">
            Historical recalculation impact preview and execution are restricted strictly to
            the College Owner. College Administrators have read-only access to intents and history.
          </p>
        </Alert>
      </PageContainer>
    );
  }

  if (isResultFeatureDisabledError(intentsQuery.error)) {
    return (
      <PageContainer title="Impact Preview">
        <FeatureUnavailableState
          title="Historical Recalculation Not Enabled"
          detail="Phase 09 historical recalculation endpoints (app.results.processing.enabled) are currently disabled."
        />
      </PageContainer>
    );
  }

  const parsedAttemptIds = parseAttemptIds(attemptIdsInput);

  const invalidatePreview = () => {
    setPreviewResult(null);
    setConfirmedChecked(false);
    setStaleMessage(null);
    setErrorMessage(null);
    setConfirmResult(null);
  };

  const handleGeneratePreview = async () => {
    const targetPv = Number(targetPolicyVersionId);
    if (!Number.isInteger(targetPv) || targetPv <= 0) {
      setErrorMessage('Enter a valid positive Target Policy Version ID.');
      return;
    }
    if (parsedAttemptIds.length === 0) {
      setErrorMessage('Enter at least one valid Examination Attempt ID.');
      return;
    }
    if (!reason.trim()) {
      setErrorMessage('Enter a mandatory reason before generating an impact preview.');
      return;
    }

    setErrorMessage(null);
    setStaleMessage(null);
    setConfirmedChecked(false);
    setConfirmResult(null);
    try {
      const res = await previewMutation.mutateAsync({
        intentId: intentId ? Number(intentId) : null,
        mode,
        targetPolicyVersionId: targetPv,
        attemptIds: parsedAttemptIds,
        reason: reason.trim(),
      });
      setPreviewResult(res);
      setIdempotencyKey(generateIdempotencyKey('recalc'));
    } catch (err: unknown) {
      if (isResultFeatureDisabledError(err)) {
        setErrorMessage('Historical recalculation endpoints are currently disabled.');
      } else {
        setErrorMessage(
          err instanceof Error ? err.message : 'Unable to generate recalculation impact preview.'
        );
      }
    }
  };

  const eligibleAttempts = (previewResult?.attempts ?? []).filter((a) => a.eligible);
  const blockedAttempts = (previewResult?.attempts ?? []).filter((a) => !a.eligible);
  const canConfirm =
    Boolean(previewResult) &&
    previewResult!.eligibleCount > 0 &&
    previewResult!.blockedCount === 0 &&
    confirmedChecked &&
    reason.trim().length > 0 &&
    !staleMessage &&
    !confirmMutation.isPending;

  const handleConfirm = async () => {
    if (!canConfirm || !previewResult || inFlightRef.current) return;

    const prompt = await Swal.fire({
      icon: 'warning',
      title: 'Confirm Atomic Historical Recalculation?',
      text: `Execute atomic historical recalculation for ${previewResult.eligibleCount} attempt(s) under Policy v${targetPolicyVersionId}? Earlier historical revisions will remain immutable.`,
      showCancelButton: true,
      confirmButtonText: 'Confirm Recalculation',
      cancelButtonText: 'Cancel',
    });
    if (!prompt.isConfirmed) return;

    inFlightRef.current = true;
    setErrorMessage(null);
    setStaleMessage(null);
    try {
      const res = await confirmMutation.mutateAsync({
        idempotencyKey,
        intentId: previewResult.intentId ?? (intentId ? Number(intentId) : null),
        mode: previewResult.mode,
        targetPolicyVersionId: Number(targetPolicyVersionId),
        impactDigest: previewResult.impactDigest,
        dependencyDigest: previewResult.dependencyDigest,
        reason: reason.trim(),
        attempts: eligibleAttempts.map((a) => ({
          attemptId: a.attemptId,
          expectedAttemptVersion: a.attemptVersion,
          expectedEffectiveRevisionId: a.currentEffectiveRevisionId ?? 0,
          expectedPolicyVersionId: a.currentPolicyVersionId ?? 0,
        })),
      });
      setConfirmResult(res);
      await Swal.fire({
        icon: res.run.status === 'FAILED' ? 'error' : 'success',
        title: `Recalculation ${res.run.status}`,
        text: `Run RUN-${res.run.id} completed with status ${res.run.status}.`,
      });
    } catch (err: unknown) {
      const msg =
        err instanceof Error ? err.message : 'Unable to confirm historical recalculation.';
      if (isStaleOrConflictError(err)) {
        setConfirmedChecked(false);
        setStaleMessage(
          `${msg} Please generate a fresh impact preview and explicitly reconfirm.`
        );
      } else {
        // Preserve idempotencyKey on ambiguous network/server errors
        setErrorMessage(msg);
      }
    } finally {
      inFlightRef.current = false;
    }
  };

  return (
    <PageContainer
      title="Impact Preview"
      subtitle="Owner-only, server-produced read-only impact preview for approved historical recalculation scope."
      breadcrumbs={[
        { label: 'Historical Recalculation', href: '/college/results/recalculation/intents' },
        { label: 'Recalculation Intents', href: '/college/results/recalculation/intents' },
        { label: 'Impact Preview' },
      ]}
      actions={
        <Link to="/college/results/recalculation/intents">
          <Button variant="secondary">Back to Intents</Button>
        </Link>
      }
    >
      {/* Owner-Only Preview Notice */}
      <div className="flex items-center gap-2 rounded-lg border border-sky-500/30 bg-sky-500/10 px-4 py-3 text-xs text-sky-800 dark:text-sky-200">
        <Lock className="h-4 w-4 shrink-0" />
        <span>
          <strong>Owner-only Preview</strong> | This is a server-produced, read-only impact preview
          for the approved historical scope. No values can be edited.
        </span>
      </div>

      {/* Scope Selection Form */}
      <Card>
        <CardHeader title="Recalculation Scope" />
        <CardBody className="space-y-4">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <div>
              <label className="mb-1 block text-xs font-medium text-content-secondary">
                Recalculation Mode
              </label>
              <Select
                aria-label="Recalculation Mode"
                value={mode}
                onChange={(e) => {
                  setMode(e.target.value as RecalculationMode);
                  invalidatePreview();
                }}
                options={[
                  {
                    value: 'AUTHORIZED_POLICY_AMENDMENT',
                    label: 'Authorized Policy Amendment',
                  },
                  {
                    value: 'HISTORICAL_POLICY',
                    label: 'Historical Policy',
                  },
                ]}
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-content-secondary">
                Deferred Intent (Optional for Historical)
              </label>
              <Select
                aria-label="Deferred Intent"
                value={intentId}
                onChange={(e) => {
                  setIntentId(e.target.value);
                  invalidatePreview();
                }}
                options={[
                  { value: '', label: 'None / Historical Policy' },
                  ...deferredIntents.map((i) => ({
                    value: String(i.id),
                    label: `INT-${i.id} (v${i.priorPolicyVersionId} -> v${i.nextPolicyVersionId})`,
                  })),
                ]}
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-content-secondary">
                Target Policy Version ID
              </label>
              <Input
                aria-label="Target Policy Version ID"
                value={targetPolicyVersionId}
                onChange={(e) => {
                  setTargetPolicyVersionId(e.target.value);
                  invalidatePreview();
                }}
                placeholder="e.g. 3"
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-content-secondary">
                Examination Attempt IDs
              </label>
              <Input
                aria-label="Examination Attempt IDs"
                value={attemptIdsInput}
                onChange={(e) => {
                  setAttemptIdsInput(e.target.value);
                  invalidatePreview();
                }}
                placeholder="e.g. 101, 102"
              />
            </div>
          </div>

          <div>
            <label
              htmlFor="recalc-reason"
              className="mb-1 block text-xs font-medium text-content-secondary"
            >
              Reason (Mandatory) <span className="text-rose-500">*</span>
            </label>
            <textarea
              id="recalc-reason"
              rows={2}
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder="Enter mandatory authorization reason for historical recalculation…"
              className="w-full rounded-lg border border-line bg-surface px-3 py-2 text-sm text-content-primary focus:border-primary focus:outline-none"
            />
          </div>

          <div className="flex justify-end">
            <Button
              variant="primary"
              onClick={handleGeneratePreview}
              disabled={previewMutation.isPending || confirmMutation.isPending}
            >
              {previewMutation.isPending ? 'Generating Preview…' : 'Generate Impact Preview'}
            </Button>
          </div>
        </CardBody>
      </Card>

      {errorMessage && (
        <Alert variant="error" title="Recalculation Error">
          <p className="text-sm">{errorMessage}</p>
        </Alert>
      )}

      {staleMessage && (
        <Alert variant="warning" title="Preview Is Stale — Reconfirmation Required">
          <p className="text-sm">{staleMessage}</p>
        </Alert>
      )}

      {/* Preview Output */}
      {previewResult && (
        <>
          <div className="grid grid-cols-1 gap-3 rounded-lg border border-line bg-surface p-4 text-xs sm:grid-cols-2 lg:grid-cols-4">
            <div>
              <p className="text-content-secondary">Scope Summary</p>
              <p className="mt-1 font-semibold text-content-primary">
                {previewResult.eligibleCount} eligible · {previewResult.blockedCount} blocked ·{' '}
                {previewResult.changedCount} changed · {previewResult.unchangedCount} unchanged
              </p>
            </div>
            <div>
              <p className="text-content-secondary">Impact Digest</p>
              <p className="mt-1 truncate font-mono text-content-primary">
                {previewResult.impactDigest}
              </p>
            </div>
            <div>
              <p className="text-content-secondary">Dependency Digest</p>
              <p className="mt-1 truncate font-mono text-content-primary">
                {previewResult.dependencyDigest}
              </p>
            </div>
            <div>
              <p className="text-content-secondary">Idempotency Key</p>
              <p className="mt-1 truncate font-mono text-content-primary">{idempotencyKey}</p>
            </div>
          </div>

          {/* Subject Result Impact */}
          <Card>
            <CardHeader title="Subject Result Impact" />
            <CardBody>
              <div className="overflow-x-auto">
                <table className="min-w-full divide-y divide-line text-sm">
                  <thead className="bg-subtle">
                    <tr>
                      <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                        Attempt
                      </th>
                      <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                        Subject
                      </th>
                      <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                        Marks (Before → After)
                      </th>
                      <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                        Grade (Before → After)
                      </th>
                      <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                        GP (Before → After)
                      </th>
                      <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                        Change
                      </th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-line">
                    {previewResult.attempts.flatMap((att) =>
                      att.subjectDeltas.map((sd) => (
                        <tr key={`${att.attemptId}-${sd.canonicalCurriculumSubjectId}`}>
                          <td className="px-3 py-2 font-mono text-xs">Att #{att.attemptId}</td>
                          <td className="px-3 py-2 font-mono text-xs font-semibold">
                            {sd.subjectCode}
                          </td>
                          <td className="px-3 py-2 font-mono text-xs">
                            {sd.beforeMarks?.text ?? '—'} → {sd.afterMarks?.text ?? '—'}
                          </td>
                          <td className="px-3 py-2 font-mono text-xs">
                            {sd.beforeGrade ?? '—'} → {sd.afterGrade ?? '—'}
                          </td>
                          <td className="px-3 py-2 font-mono text-xs">
                            {sd.beforeGradePoints?.text ?? '—'} →{' '}
                            {sd.afterGradePoints?.text ?? '—'}
                          </td>
                          <td className="px-3 py-2">
                            {sd.blocked ? (
                              <ResultStatusBadge status="BLOCKED" />
                            ) : sd.changed ? (
                              <ResultStatusBadge status="PREVIEWED" label="CHANGED" />
                            ) : (
                              <ResultStatusBadge status="DRAFT" label="UNCHANGED" />
                            )}
                          </td>
                        </tr>
                      ))
                    )}
                  </tbody>
                </table>
              </div>
            </CardBody>
          </Card>

          {/* Aggregated Result Impact & Blockers */}
          <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
            <Card>
              <CardHeader title="Aggregated Result Impact" />
              <CardBody>
                <div className="overflow-x-auto">
                  <table className="min-w-full divide-y divide-line text-sm">
                    <thead className="bg-subtle">
                      <tr>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                          Attempt / Metric
                        </th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                          Before
                        </th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                          After
                        </th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                          Change
                        </th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-line">
                      {previewResult.attempts.flatMap((att) =>
                        att.semesterAggregateDeltas.map((ad) => (
                          <tr key={`${att.attemptId}-${ad.metricCode}`}>
                            <td className="px-3 py-2 text-xs font-medium">
                              Att #{att.attemptId} · {ad.metricCode}
                            </td>
                            <td className="px-3 py-2 font-mono text-xs">
                              {ad.beforeValue?.text ?? '—'}
                            </td>
                            <td className="px-3 py-2 font-mono text-xs font-semibold">
                              {ad.afterValue?.text ?? '—'}
                            </td>
                            <td className="px-3 py-2">
                              <ResultStatusBadge
                                status={ad.changed ? 'PREVIEWED' : 'DRAFT'}
                                label={ad.changed ? 'CHANGED' : 'UNCHANGED'}
                              />
                            </td>
                          </tr>
                        ))
                      )}
                    </tbody>
                  </table>
                </div>
              </CardBody>
            </Card>

            <Card>
              <CardHeader title="Downstream & Blockers" />
              <CardBody className="space-y-3 text-sm">
                {blockedAttempts.length === 0 ? (
                  <div className="flex items-center gap-2 font-medium text-emerald-600 dark:text-emerald-400">
                    <CheckCircle2 className="h-4 w-4" />
                    <span>No blockers. Approved scope is eligible for atomic confirmation.</span>
                  </div>
                ) : (
                  <ul className="space-y-2">
                    {blockedAttempts.map((b) => (
                      <li
                        key={b.attemptId}
                        className="flex items-start gap-2 rounded-md border border-rose-500/30 bg-rose-500/5 p-2.5 text-xs"
                      >
                        <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-rose-500" />
                        <div>
                          <p className="font-semibold">
                            Att #{b.attemptId} ({b.blockCode ?? 'BLOCKED'})
                          </p>
                          <p className="text-content-secondary">
                            {b.blockReason ?? 'Attempt is blocked from historical recalculation.'}
                          </p>
                        </div>
                      </li>
                    ))}
                  </ul>
                )}
                {eligibleAttempts.some((a) => a.cumulativeImpactSemesterIds.length > 0) && (
                  <p className="text-xs text-content-secondary">
                    Downstream cumulative aggregates will be atomically recomputed for affected
                    semesters:{' '}
                    {Array.from(
                      new Set(
                        eligibleAttempts.flatMap((a) => a.cumulativeImpactSemesterIds)
                      )
                    ).join(', ')}
                    .
                  </p>
                )}
              </CardBody>
            </Card>
          </div>

          {/* Outcome or Confirmation Bar */}
          {confirmResult ? (
            <Card>
              <CardHeader
                title={`Recalculation Outcome · RUN-${confirmResult.run.id}`}
                action={<ResultStatusBadge status={confirmResult.run.status} />}
              />
              <CardBody className="flex flex-wrap items-center justify-between gap-3">
                <p className="text-sm text-content-secondary">
                  Atomic recalculation finished with status{' '}
                  <strong>{confirmResult.run.status}</strong> (
                  {confirmResult.outcomes.length} attempt outcome(s)).
                </p>
                <Link to={`/college/results/recalculation/history/${confirmResult.run.id}`}>
                  <Button variant="primary">View Run Detail</Button>
                </Link>
              </CardBody>
            </Card>
          ) : (
            <Card>
              <CardBody className="space-y-4">
                <label className="flex cursor-pointer items-start gap-3 text-sm text-content-primary">
                  <input
                    type="checkbox"
                    checked={confirmedChecked}
                    onChange={(e) => setConfirmedChecked(e.target.checked)}
                    disabled={confirmMutation.isPending || Boolean(staleMessage)}
                    className="mt-1 h-4 w-4 rounded border-line text-primary focus:ring-primary"
                  />
                  <span>I confirm this approved historical scope.</span>
                </label>

                <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line pt-4">
                  <p className="text-xs text-content-secondary">
                    Confirmation is bound to this server preview. Any scope change requires a
                    fresh preview.
                  </p>
                  <div className="flex gap-2">
                    <Link to="/college/results/recalculation/intents">
                      <Button variant="secondary" disabled={confirmMutation.isPending}>
                        Cancel
                      </Button>
                    </Link>
                    <Button
                      variant="primary"
                      onClick={handleConfirm}
                      disabled={!canConfirm}
                    >
                      {confirmMutation.isPending
                        ? 'Confirming…'
                        : 'Confirm Recalculation'}
                    </Button>
                  </div>
                </div>
              </CardBody>
            </Card>
          )}
        </>
      )}
    </PageContainer>
  );
};
