import React, { useEffect, useMemo, useRef, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import Swal from 'sweetalert2';
import { AlertTriangle, FileText } from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, LoadingSpinner, Select } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import {
  FeatureUnavailableState,
  ResultStatusBadge,
} from '@/components/results/ResultStatusBadge';
import {
  useDiscrepancyDetail,
  useReviewDiscrepancy,
} from '@/hooks/useResultProcessing';
import { isApiError } from '@/services/api';
import { isResultFeatureDisabledError } from '@/services/resultService';
import type {
  DiscrepancyDecision,
  DiscrepancySubjectDetailView,
} from '@/types/resultProcessing';

function fmtDec(val?: { text: string } | null): string {
  return val?.text ?? '—';
}

function hasOfficialEvidence(s?: DiscrepancySubjectDetailView | null): boolean {
  if (!s) return false;
  return Boolean(s.officialOutcome || s.officialMarks || s.officialGrade);
}

function hasCalculatedEvidence(s?: DiscrepancySubjectDetailView | null): boolean {
  if (!s) return false;
  return Boolean(s.calculatedOutcome || s.calculatedMarks || s.calculatedGrade);
}

export const DiscrepancyDetailPage: React.FC = () => {
  const { revisionId: rawRevisionId } = useParams<{ revisionId: string }>();
  const revisionId = Number(rawRevisionId ?? '0');
  const detailQuery = useDiscrepancyDetail(
    Number.isFinite(revisionId) && revisionId > 0 ? revisionId : 0
  );
  const reviewMutation = useReviewDiscrepancy();

  const [selectedSubjectId, setSelectedSubjectId] = useState<string>('');
  const [decision, setDecision] = useState<DiscrepancyDecision | ''>('');
  const [reason, setReason] = useState<string>('');
  const [conflictMessage, setConflictMessage] = useState<string | null>(null);
  const inFlightRef = useRef(false);

  const reviewableSubjects = useMemo(() => {
    const subjects = detailQuery.data?.subjects ?? [];
    return subjects.filter((s) => s.discrepancyDisposition === 'REVIEW_REQUIRED');
  }, [detailQuery.data?.subjects]);

  useEffect(() => {
    if (reviewableSubjects.length > 0 && !selectedSubjectId) {
      setSelectedSubjectId(String(reviewableSubjects[0].subjectOutcomeId));
    }
  }, [reviewableSubjects, selectedSubjectId]);

  const activeSubject = useMemo(() => {
    if (!detailQuery.data) return undefined;
    return (
      detailQuery.data.subjects.find(
        (s) => String(s.subjectOutcomeId) === selectedSubjectId
      ) ??
      reviewableSubjects[0] ??
      detailQuery.data.subjects[0]
    );
  }, [detailQuery.data, selectedSubjectId, reviewableSubjects]);

  if (!Number.isFinite(revisionId) || revisionId <= 0) {
    return (
      <PageContainer title="Discrepancy Detail">
        <Alert variant="error" title="Invalid Revision ID">
          <p className="text-sm">The requested authoritative revision identifier is invalid.</p>
        </Alert>
      </PageContainer>
    );
  }

  if (detailQuery.isLoading) {
    return (
      <PageContainer
        title={`Discrepancy Detail · Rev #${revisionId}`}
        breadcrumbs={[
          { label: 'Result Processing', href: '/college/results/processing' },
          {
            label: 'Discrepancy Management',
            href: '/college/results/processing/discrepancies',
          },
          { label: `Rev #${revisionId}` },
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
        title={`Discrepancy Detail · Rev #${revisionId}`}
        breadcrumbs={[
          { label: 'Result Processing', href: '/college/results/processing' },
          {
            label: 'Discrepancy Management',
            href: '/college/results/processing/discrepancies',
          },
          { label: `Rev #${revisionId}` },
        ]}
      >
        <FeatureUnavailableState
          title="Result Processing Not Enabled"
          detail="Phase 09 result processing and discrepancy endpoints (app.results.processing.enabled) are currently disabled."
        />
      </PageContainer>
    );
  }

  if (isApiError(detailQuery.error) && detailQuery.error.status === 403) {
    return (
      <PageContainer title={`Discrepancy Detail · Rev #${revisionId}`}>
        <Alert variant="error" title="Access Denied">
          <p className="text-sm">
            You are not authorized to inspect or review this discrepancy revision.
          </p>
        </Alert>
      </PageContainer>
    );
  }

  if (detailQuery.isError || !detailQuery.data) {
    return (
      <PageContainer
        title={`Discrepancy Detail · Rev #${revisionId}`}
        breadcrumbs={[
          { label: 'Result Processing', href: '/college/results/processing' },
          {
            label: 'Discrepancy Management',
            href: '/college/results/processing/discrepancies',
          },
          { label: `Rev #${revisionId}` },
        ]}
      >
        <Alert variant="error" title="Unable to Load Discrepancy Detail">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-sm">
              {detailQuery.error instanceof Error
                ? detailQuery.error.message
                : 'Authoritative revision discrepancy detail was not found.'}
            </p>
            <Link to="/college/results/processing/discrepancies">
              <Button variant="secondary" size="sm">
                Back to Queue
              </Button>
            </Link>
          </div>
        </Alert>
      </PageContainer>
    );
  }

  const detail = detailQuery.data;
  const canReviewRevision = detail.reviewable && reviewableSubjects.length > 0;
  const officialAllowed = hasOfficialEvidence(activeSubject);
  const calculatedAllowed = hasCalculatedEvidence(activeSubject);
  const canSubmitReview =
    canReviewRevision &&
    Boolean(activeSubject) &&
    activeSubject?.discrepancyDisposition === 'REVIEW_REQUIRED' &&
    (decision === 'APPROVED_OFFICIAL' || decision === 'APPROVED_CALCULATED') &&
    reason.trim().length > 0 &&
    !reviewMutation.isPending;

  const handleSubmitReview = async () => {
    if (!canSubmitReview || !activeSubject || inFlightRef.current) return;
    if (decision !== 'APPROVED_OFFICIAL' && decision !== 'APPROVED_CALCULATED') return;

    const prompt = await Swal.fire({
      icon: 'question',
      title: 'Confirm Discrepancy Resolution?',
      text: `Apply ${decision.replace(/_/g, ' ')} for ${activeSubject.subjectCode} on Revision #${detail.revisionId}?`,
      showCancelButton: true,
      confirmButtonText: 'Review & Confirm',
      cancelButtonText: 'Cancel',
    });
    if (!prompt.isConfirmed) return;

    inFlightRef.current = true;
    setConflictMessage(null);
    try {
      const res = await reviewMutation.mutateAsync({
        revisionId: detail.revisionId,
        scopeKind: 'SUBJECT',
        subjectOutcomeId: activeSubject.subjectOutcomeId,
        decision,
        reason: reason.trim(),
        expectedAttemptVersion: detail.attemptVersion,
      });
      setDecision('');
      setReason('');
      await detailQuery.refetch();
      await Swal.fire({
        icon: 'success',
        title: 'Discrepancy Reviewed',
        text: `Revision #${detail.revisionId} discrepancy state is now ${res.revisionDiscrepancyState}.`,
      });
    } catch (err: unknown) {
      const msg =
        err instanceof Error ? err.message : 'Unable to submit discrepancy review.';
      // Preserve entered reason on conflict / recoverable error and refresh detail
      if (isApiError(err) && (err.status === 409 || err.status === 422)) {
        setConflictMessage(
          `${msg} Refreshed evidence has been loaded; please verify and reconfirm.`
        );
        await detailQuery.refetch();
      } else {
        setConflictMessage(msg);
      }
    } finally {
      inFlightRef.current = false;
    }
  };

  return (
    <PageContainer
      title="Discrepancy Detail"
      subtitle={`Authoritative Revision #${detail.revisionId} (Rev ${detail.revisionNumber}) · Attempt #${detail.attemptId} (v${detail.attemptVersion})`}
      breadcrumbs={[
        { label: 'Result Processing', href: '/college/results/processing' },
        {
          label: 'Discrepancy Management',
          href: '/college/results/processing/discrepancies',
        },
        { label: `Rev #${detail.revisionId}` },
      ]}
      actions={
        <div className="flex items-center gap-2">
          <ResultStatusBadge status={detail.discrepancyState} />
          <Link to="/college/results/processing/discrepancies">
            <Button variant="secondary">Back to Queue</Button>
          </Link>
        </div>
      }
    >
      {/* Student & Historical Policy Metadata */}
      <Card>
        <CardBody className="grid grid-cols-1 gap-4 text-sm sm:grid-cols-2 lg:grid-cols-4">
          <div>
            <p className="text-xs text-content-secondary">Student</p>
            <p className="font-semibold text-content-primary">{detail.fullName}</p>
            <p className="font-mono text-xs text-content-secondary">{detail.studentCode}</p>
          </div>
          <div>
            <p className="text-xs text-content-secondary">Hall Ticket</p>
            <p className="font-mono font-semibold text-content-primary">
              {detail.hallTicketNumber}
            </p>
          </div>
          <div>
            <p className="text-xs text-content-secondary">Course / Semester</p>
            <p className="font-semibold text-content-primary">
              {detail.courseCode} · Semester {detail.semesterNumber}
            </p>
            <p className="text-xs text-content-secondary">
              {detail.examSessionCode} · {detail.coverageKind}
            </p>
          </div>
          <div>
            <p className="text-xs text-content-secondary">Historical Policy &amp; Rule</p>
            <p className="font-semibold text-content-primary">
              {detail.policyName} (v{detail.policyVersionId})
            </p>
            <p className="text-xs text-content-secondary">
              {detail.processingMode} · Rule:{' '}
              {detail.discrepancyDispositionRule ?? 'NONE'}
              {detail.toleranceDecimal ? ` (Tol: ${detail.toleranceDecimal.text})` : ''}
            </p>
          </div>
        </CardBody>
      </Card>

      {/* Non-reviewable Governance Alert */}
      {!canReviewRevision && (
        <Alert variant="warning" title="Resolution Controls Disabled">
          <p className="text-sm">
            {detail.nonReviewableReason ??
              'This revision is not eligible for ordinary discrepancy review.'}
          </p>
        </Alert>
      )}

      {conflictMessage && (
        <Alert variant="error" title="Discrepancy Review Conflict / Error">
          <p className="text-sm">{conflictMessage}</p>
        </Alert>
      )}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
        {/* Left 2 Columns: Official vs Calculated vs Effective Values */}
        <div className="space-y-4 lg:col-span-2">
          {detail.subjects.map((subj) => (
            <Card key={subj.subjectOutcomeId}>
              <CardHeader
                title={`${subj.subjectCode} · ${subj.unitType} (${subj.requirementType})`}
                subtitle={`Disposition: ${subj.discrepancyDisposition ?? 'NONE'}`}
                action={
                  <ResultStatusBadge
                    status={subj.discrepancyDisposition ?? 'NONE'}
                  />
                }
              />
              <CardBody className="space-y-4">
                <div className="overflow-x-auto">
                  <table className="min-w-full divide-y divide-line text-sm">
                    <thead className="bg-subtle">
                      <tr>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                          Metric
                        </th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                          Official
                        </th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                          Calculated
                        </th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                          Effective
                        </th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-line">
                      <tr>
                        <td className="px-3 py-2 font-medium text-content-primary">Marks</td>
                        <td className="px-3 py-2 font-mono">{fmtDec(subj.officialMarks)}</td>
                        <td className="px-3 py-2 font-mono">{fmtDec(subj.calculatedMarks)}</td>
                        <td className="px-3 py-2 font-mono font-semibold">
                          {subj.effectiveMarks ? subj.effectiveMarks.text : 'Unresolved'}
                        </td>
                      </tr>
                      <tr>
                        <td className="px-3 py-2 font-medium text-content-primary">Grade</td>
                        <td className="px-3 py-2 font-mono">{subj.officialGrade ?? '—'}</td>
                        <td className="px-3 py-2 font-mono">{subj.calculatedGrade ?? '—'}</td>
                        <td className="px-3 py-2 font-mono font-semibold">
                          {subj.effectiveGrade ?? 'Unresolved'}
                        </td>
                      </tr>
                      <tr>
                        <td className="px-3 py-2 font-medium text-content-primary">
                          Grade Points
                        </td>
                        <td className="px-3 py-2 font-mono">
                          {fmtDec(subj.officialGradePoints)}
                        </td>
                        <td className="px-3 py-2 font-mono">
                          {fmtDec(subj.calculatedGradePoints)}
                        </td>
                        <td className="px-3 py-2 font-mono font-semibold">
                          {subj.effectiveGradePoints
                            ? subj.effectiveGradePoints.text
                            : 'Unresolved'}
                        </td>
                      </tr>
                      <tr>
                        <td className="px-3 py-2 font-medium text-content-primary">
                          Earned Credits
                        </td>
                        <td className="px-3 py-2 font-mono">
                          {fmtDec(subj.officialEarnedCredits)}
                        </td>
                        <td className="px-3 py-2 font-mono">
                          {fmtDec(subj.calculatedEarnedCredits)}
                        </td>
                        <td className="px-3 py-2 font-mono font-semibold">
                          {subj.effectiveEarnedCredits
                            ? subj.effectiveEarnedCredits.text
                            : 'Unresolved'}
                        </td>
                      </tr>
                      <tr>
                        <td className="px-3 py-2 font-medium text-content-primary">Outcome</td>
                        <td className="px-3 py-2">{subj.officialOutcome ?? '—'}</td>
                        <td className="px-3 py-2">{subj.calculatedOutcome ?? '—'}</td>
                        <td className="px-3 py-2 font-semibold">
                          {subj.effectiveOutcome ?? 'Unresolved'}
                        </td>
                      </tr>
                    </tbody>
                  </table>
                </div>

                {subj.components.length > 0 && (
                  <div className="rounded-md border border-line bg-subtle/40 p-3">
                    <p className="mb-2 text-xs font-semibold text-content-secondary">
                      Assessment Components
                    </p>
                    <div className="overflow-x-auto">
                      <table className="min-w-full divide-y divide-line text-xs">
                        <thead>
                          <tr>
                            <th className="px-2 py-1 text-left">Component</th>
                            <th className="px-2 py-1 text-left">Official</th>
                            <th className="px-2 py-1 text-left">Calculated</th>
                            <th className="px-2 py-1 text-left">Effective</th>
                            <th className="px-2 py-1 text-left">Max / Pass</th>
                          </tr>
                        </thead>
                        <tbody className="divide-y divide-line">
                          {subj.components.map((c) => (
                            <tr key={c.id}>
                              <td className="px-2 py-1 font-mono font-medium">
                                {c.componentCode}
                              </td>
                              <td className="px-2 py-1 font-mono">{fmtDec(c.officialMarks)}</td>
                              <td className="px-2 py-1 font-mono">
                                {fmtDec(c.calculatedMarks)}
                              </td>
                              <td className="px-2 py-1 font-mono">
                                {c.effectiveMarks ? c.effectiveMarks.text : 'Unresolved'}
                              </td>
                              <td className="px-2 py-1 font-mono">
                                {fmtDec(c.maxMarks)} / {fmtDec(c.passMarks)}
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  </div>
                )}

                {subj.discrepancyDisposition === 'REVIEW_REQUIRED' &&
                  subj.effectiveOutcome == null && (
                    <div className="flex items-center gap-2 rounded-md border border-amber-500/30 bg-amber-500/10 px-3 py-2 text-xs text-amber-800 dark:text-amber-200">
                      <AlertTriangle className="h-4 w-4 shrink-0" />
                      <span>
                        Discrepancy requires policy-authorized review. Effective outcome is
                        unresolved.
                      </span>
                    </div>
                  )}
              </CardBody>
            </Card>
          ))}
        </div>

        {/* Right Column: Resolution Controls & Review History */}
        <div className="space-y-4">
          <Card>
            <CardHeader title="Resolution" />
            <CardBody className="space-y-4">
              {!canReviewRevision ? (
                <p className="text-xs text-content-secondary">
                  Resolution controls are unavailable because this revision is not eligible for
                  policy-permitted discrepancy review.
                </p>
              ) : (
                <>
                  {reviewableSubjects.length > 1 && (
                    <div>
                      <label className="mb-1 block text-xs font-medium text-content-secondary">
                        Subject Outcome
                      </label>
                      <Select
                        aria-label="Subject Outcome"
                        value={selectedSubjectId}
                        onChange={(e) => {
                          setSelectedSubjectId(e.target.value);
                          setDecision('');
                        }}
                        options={reviewableSubjects.map((s) => ({
                          value: String(s.subjectOutcomeId),
                          label: s.subjectCode,
                        }))}
                      />
                    </div>
                  )}

                  <div className="space-y-2">
                    <label className="flex cursor-pointer items-center gap-2 text-sm">
                      <input
                        type="radio"
                        name="discrepancy-decision"
                        value="APPROVED_OFFICIAL"
                        checked={decision === 'APPROVED_OFFICIAL'}
                        onChange={() => setDecision('APPROVED_OFFICIAL')}
                        disabled={!officialAllowed || reviewMutation.isPending}
                      />
                      <span>Approve Official Result</span>
                    </label>
                    <label className="flex cursor-pointer items-center gap-2 text-sm">
                      <input
                        type="radio"
                        name="discrepancy-decision"
                        value="APPROVED_CALCULATED"
                        checked={decision === 'APPROVED_CALCULATED'}
                        onChange={() => setDecision('APPROVED_CALCULATED')}
                        disabled={!calculatedAllowed || reviewMutation.isPending}
                      />
                      <span>Approve Calculated Result</span>
                    </label>
                  </div>

                  <div>
                    <label
                      htmlFor="discrepancy-reason"
                      className="mb-1 block text-xs font-medium text-content-secondary"
                    >
                      Reason <span className="text-rose-500">*</span>
                    </label>
                    <textarea
                      id="discrepancy-reason"
                      rows={4}
                      value={reason}
                      onChange={(e) => setReason(e.target.value)}
                      disabled={reviewMutation.isPending}
                      placeholder="Enter mandatory audit justification for this resolution…"
                      className="w-full rounded-lg border border-line bg-surface px-3 py-2 text-sm text-content-primary focus:border-primary focus:outline-none"
                    />
                  </div>

                  <div className="flex justify-end gap-2">
                    <Link to="/college/results/processing/discrepancies">
                      <Button variant="secondary" disabled={reviewMutation.isPending}>
                        Cancel
                      </Button>
                    </Link>
                    <Button
                      variant="primary"
                      onClick={handleSubmitReview}
                      disabled={!canSubmitReview}
                    >
                      {reviewMutation.isPending ? 'Submitting…' : 'Review & Confirm'}
                    </Button>
                  </div>
                </>
              )}
            </CardBody>
          </Card>

          <Card>
            <CardHeader title="Review History" />
            <CardBody>
              {detail.reviews.length === 0 ? (
                <div className="py-6 text-center text-xs text-content-secondary">
                  <FileText className="mx-auto mb-2 h-6 w-6 opacity-50" />
                  <p>No previous review for this revision.</p>
                </div>
              ) : (
                <ul className="space-y-3">
                  {detail.reviews.map((rev) => (
                    <li
                      key={rev.id}
                      className="rounded-md border border-line bg-subtle/40 p-3 text-xs"
                    >
                      <div className="flex items-center justify-between gap-2">
                        <ResultStatusBadge status={rev.decision} />
                        <span className="text-content-secondary">
                          {new Date(rev.reviewedAt).toLocaleString()}
                        </span>
                      </div>
                      <p className="mt-1.5 text-content-primary">{rev.reason}</p>
                      <p className="mt-1 font-mono text-content-secondary">
                        Official: {rev.officialValueText ?? '—'} · Calculated:{' '}
                        {rev.calculatedValueText ?? '—'}
                      </p>
                    </li>
                  ))}
                </ul>
              )}
            </CardBody>
          </Card>
        </div>
      </div>
    </PageContainer>
  );
};
