import React, { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import Swal from 'sweetalert2';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, Input, LoadingSpinner, Select } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import { DecimalTextInput } from '@/components/results/DecimalTextInput';
import { PreliminaryIssueList } from '@/components/results/PreliminaryIssueList';
import { FeatureUnavailableState, ResultStatusBadge } from '@/components/results/ResultStatusBadge';
import {
  useConfirmCandidateMutation,
  useExamContexts,
  useInvalidateResults,
  useManualDraftDetail,
  useManualFieldPlan,
  useManualStudents,
  usePublicationReleases,
} from '@/hooks/useResults';
import { notifyForm } from '@/lib/formNotifications';
import { isApiError } from '@/services/api';
import {
  generateIdempotencyKey,
  isResultFeatureDisabledError,
  resultService,
} from '@/services/resultService';
import type { ManualDraftObservationInput, ManualFieldPlan } from '@/types/results';

interface SubjectEntryState {
  marks: string;
  gradeCode: string;
  exceptionalStatus: string;
}

export const ManualResultEntryPage: React.FC = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const draftIdParam = searchParams.get('draftId');
  const activeDraftId = draftIdParam ? Number(draftIdParam) : undefined;

  const contexts = useExamContexts();
  const [selectedContextId, setSelectedContextId] = useState<number | undefined>();
  const releases = usePublicationReleases(selectedContextId);
  const [selectedReleaseId, setSelectedReleaseId] = useState<number | undefined>();
  const [studentSearch, setStudentSearch] = useState('');
  const students = useManualStudents({
    search: studentSearch,
    examContextId: selectedContextId,
    page: 0,
    size: 10,
  });
  const [selectedEnrollmentId, setSelectedEnrollmentId] = useState<number | undefined>();
  const [evidenceReference, setEvidenceReference] = useState('');

  const fieldPlanQuery = useManualFieldPlan(
    activeDraftId ? undefined : selectedEnrollmentId,
    activeDraftId ? undefined : selectedContextId,
    activeDraftId ? undefined : selectedReleaseId
  );
  const draftQuery = useManualDraftDetail(activeDraftId);
  const inv = useInvalidateResults();
  const confirmMutation = useConfirmCandidateMutation(activeDraftId ?? 0);

  const [subjectEntries, setSubjectEntries] = useState<Record<number, SubjectEntryState>>({});
  const [aggregateEntries, setAggregateEntries] = useState<Record<string, string>>({});
  const [showPreview, setShowPreview] = useState(false);
  const [staleConflict, setStaleConflict] = useState(false);
  const [busy, setBusy] = useState(false);
  const [idempotencyKey, setIdempotencyKey] = useState(() => generateIdempotencyKey('man'));

  const draft = draftQuery.data;
  const candDetail = draft?.candidateDetail;
  const cand = candDetail?.candidate;
  const plan: ManualFieldPlan | undefined = draft?.fieldPlan ?? fieldPlanQuery.data;
  const isConfirmed = cand?.lifecycleState === 'CONFIRMED';

  useEffect(() => {
    if (!candDetail) return;
    const nextSubjects: Record<number, SubjectEntryState> = {};
    const nextAggs: Record<string, string> = {};
    for (const obs of candDetail.observations) {
      if (obs.scopeKind === 'SUBJECT' && obs.subjectAssignmentId) {
        nextSubjects[obs.subjectAssignmentId] = {
          marks: obs.numericValue ?? (obs.valueState === 'ZERO' ? '0' : ''),
          gradeCode: obs.gradeCode ?? '',
          exceptionalStatus: obs.exceptionalStatus ?? '',
        };
      } else if (obs.scopeKind === 'AGGREGATE' && obs.metricCode) {
        nextAggs[obs.metricCode] = obs.numericValue ?? '';
      }
    }
    setSubjectEntries(nextSubjects);
    setAggregateEntries(nextAggs);
  }, [candDetail]);

  if (contexts.isLoading || (activeDraftId && draftQuery.isLoading)) {
    return (
      <PageContainer title="Manual Result Entry">
        <div className="flex justify-center py-12">
          <LoadingSpinner />
        </div>
      </PageContainer>
    );
  }

  if (isResultFeatureDisabledError(contexts.error)) {
    return (
      <PageContainer title="Manual Result Entry">
        <FeatureUnavailableState />
      </PageContainer>
    );
  }

  const buildEntriesPayload = (): ManualDraftObservationInput[] => {
    if (!plan) return [];
    const list: ManualDraftObservationInput[] = [];
    for (const subj of plan.subjects) {
      if (!subj.coveredByRelease) continue;
      const entry = subjectEntries[subj.curriculumSubjectId];
      if (!entry) continue;
      const rawValue =
        entry.marks.trim() !== ''
          ? entry.marks.trim()
          : entry.exceptionalStatus.trim() !== ''
          ? entry.exceptionalStatus.trim()
          : entry.gradeCode.trim();
      if (!rawValue) continue;
      list.push({
        scope: 'SUBJECT',
        curriculumSubjectId: subj.curriculumSubjectId,
        subjectCode: subj.subjectCode,
        fieldPath: `subjects.${subj.subjectCode}`,
        rawValue,
        maxMarks: subj.subjectMaxMarks ?? null,
      });
    }
    for (const agg of plan.aggregates) {
      if (agg.requirement === 'INAPPLICABLE') continue;
      const val = aggregateEntries[agg.metricCode]?.trim() ?? '';
      if (val !== '') {
        list.push({
          scope: 'AGGREGATE',
          metricCode: agg.metricCode,
          fieldPath: agg.fieldPath,
          rawValue: val,
        });
      }
    }
    return list;
  };

  const handleSaveDraft = async () => {
    if (!plan || isConfirmed) return;
    setBusy(true);
    setStaleConflict(false);
    try {
      const entries = buildEntriesPayload();
      if (!activeDraftId) {
        if (!evidenceReference.trim()) {
          await notifyForm('error', 'Evidence reference required', 'Enter source/gazette reference.');
          setBusy(false);
          return;
        }
        const created = await resultService.createManualDraft({
          enrollmentId: plan.enrollmentId,
          examContextId: plan.examContextId,
          publicationReleaseId: plan.publicationReleaseId,
          evidenceReference: evidenceReference.trim(),
          entries,
        });
        const createdId = created.candidateDetail.candidate.id;
        inv.manualDrafts(createdId);
        setSearchParams({ draftId: String(createdId) });
        await notifyForm('success', 'Manual draft created', `Draft #${createdId} saved.`);
      } else if (cand) {
        await resultService.updateManualDraft(cand.id, {
          expectedVersion: cand.version,
          evidenceReference: evidenceReference.trim() || null,
          entries,
        });
        inv.manualDrafts(cand.id);
        await draftQuery.refetch();
        await notifyForm('success', 'Draft saved', 'Observations updated without executing calculations.');
      }
    } catch (err) {
      if (isApiError(err) && err.status === 409) {
        setStaleConflict(true);
        await notifyForm(
          'warning',
          'Stale draft conflict',
          'Another update occurred. Your entered inputs are preserved below—reload the latest draft version to merge or retry.'
        );
      } else {
        await notifyForm('error', 'Save failed', isApiError(err) ? err.message : 'Error');
      }
    } finally {
      setBusy(false);
    }
  };

  const handleGeneratePreview = async () => {
    if (!cand) return;
    setBusy(true);
    try {
      await resultService.previewManualDraft(cand.id, cand.version);
      inv.manualDrafts(cand.id);
      await draftQuery.refetch();
      setShowPreview(true);
      setIdempotencyKey(generateIdempotencyKey('man'));
    } catch (err) {
      await notifyForm('error', 'Preview failed', isApiError(err) ? err.message : 'Error');
    } finally {
      setBusy(false);
    }
  };

  const handleConfirmStaging = async () => {
    if (!cand || !cand.currentPreviewDigest) return;
    setBusy(true);
    try {
      const receipt = await confirmMutation.mutateAsync({
        expectedRevision: cand.currentRevision,
        previewDigest: cand.currentPreviewDigest,
        idempotencyKey,
        expectedVersion: cand.version,
      });
      await draftQuery.refetch();
      await notifyForm(
        'success',
        'Manual entry staged',
        `Rev ${receipt.revisionNumber}: ${receipt.confirmedCount} confirmed, ${receipt.blockedCount} blocked.`
      );
    } catch (err) {
      await notifyForm(
        'error',
        'Confirmation failed',
        isApiError(err) ? err.message : 'Unable to confirm staging.'
      );
    } finally {
      setBusy(false);
    }
  };

  const handleDiscardDraft = async () => {
    if (!cand || isConfirmed) return;
    const res = await Swal.fire({
      icon: 'warning',
      titleText: 'Discard unconfirmed manual draft?',
      text: 'This removes the unconfirmed draft. Previously confirmed evidence is unaffected.',
      showCancelButton: true,
      confirmButtonText: 'Discard Draft',
    });
    if (!res.isConfirmed) return;

    setBusy(true);
    try {
      await resultService.discardManualDraft(cand.id, cand.version);
      inv.manualDrafts();
      setSearchParams({});
      await notifyForm('success', 'Draft discarded', 'Unconfirmed manual draft removed.');
    } catch (err) {
      await notifyForm('error', 'Discard failed', isApiError(err) ? err.message : 'Error');
    } finally {
      setBusy(false);
    }
  };

  return (
    <PageContainer
      title="Individual Manual Result Entry"
      subtitle="Enter or transcribe single-student historical examination results using dynamic Curriculum allocations and exact decimal strings."
      breadcrumbs={[
        { label: 'Result Management', href: '/college/results' },
        { label: 'Manual Result Entry' },
      ]}
    >
      <div className="space-y-6">
        {!activeDraftId && (
          <Card>
            <CardHeader title="1. Select Historical Context & Student Enrollment" />
            <CardBody className="grid grid-cols-1 gap-4 sm:grid-cols-3">
              <Select
                label="Examination Context"
                value={selectedContextId ? String(selectedContextId) : ''}
                onChange={(e) => {
                  setSelectedContextId(e.target.value ? Number(e.target.value) : undefined);
                  setSelectedReleaseId(undefined);
                }}
                options={[
                  { value: '', label: 'Select examination sitting...' },
                  ...(contexts.data ?? []).map((c) => ({
                    value: String(c.id),
                    label: `${c.sessionCode} (${c.kind} · ${c.examDate})`,
                  })),
                ]}
              />
              <Select
                label="Publication Release"
                value={selectedReleaseId ? String(selectedReleaseId) : ''}
                onChange={(e) =>
                  setSelectedReleaseId(e.target.value ? Number(e.target.value) : undefined)
                }
                options={[
                  { value: '', label: 'Select publication release...' },
                  ...(releases.data ?? []).map((r) => ({
                    value: String(r.id),
                    label: `${r.releaseCode} (${r.coverageKind})`,
                  })),
                ]}
              />
              <Input
                label="Search Student (HT / ID / Name)"
                value={studentSearch}
                onChange={(e) => setStudentSearch(e.target.value)}
                placeholder="e.g. 0026BCA001"
              />
            </CardBody>

            {students.data?.content.length ? (
              <CardBody className="border-t border-line pt-3">
                <div className="divide-y divide-line rounded-lg border border-line">
                  {students.data.content.map((st) => (
                    <button
                      key={st.enrollmentId}
                      type="button"
                      onClick={() => setSelectedEnrollmentId(st.enrollmentId)}
                      className={`flex w-full items-center justify-between px-3 py-2 text-left text-sm ${
                        selectedEnrollmentId === st.enrollmentId
                          ? 'bg-primary/10 text-primary font-semibold'
                          : 'hover:bg-subtle'
                      }`}
                    >
                      <span>
                        <span className="font-mono">{st.hallTicketNumber}</span> — {st.fullName}
                      </span>
                      <span className="text-xs text-content-secondary">
                        {st.courseCode} · {st.batchCode} · Sem {st.semesterNumber}
                      </span>
                    </button>
                  ))}
                </div>
              </CardBody>
            ) : null}
          </Card>
        )}

        {draft?.dependencyChanged && (
          <Alert variant="warning" title="Historical Dependency Change Detected">
            <p className="text-sm">
              Your historical policy binding (Policy Version #{plan?.policyBinding?.policyVersionId ?? '—'}) has been
              preserved. Review warnings before confirming:
            </p>
            <ul className="mt-1 list-disc pl-5 text-xs">
              {draft.resumeWarnings.map((w, i) => (
                <li key={i}>{w}</li>
              ))}
            </ul>
          </Alert>
        )}

        {staleConflict && (
          <Alert variant="error" title="Stale Revision Conflict">
            Your unsaved edits are preserved on screen. Reload the latest draft version before
            saving.
          </Alert>
        )}

        {plan && (
          <Card>
            <CardHeader
              title={`2. Subject & Metric Observations — Enrollment #${plan.enrollmentId}`}
              action={
                cand ? (
                  <div className="flex items-center gap-2">
                    <ResultStatusBadge status={cand.lifecycleState} />
                    <span className="text-xs text-content-secondary">
                      Policy v{plan.policyBinding?.policyVersionId ?? '—'} · {plan.policyMode}
                    </span>
                  </div>
                ) : (
                  <span className="text-xs text-content-secondary">
                    Policy v{plan.policyBinding?.policyVersionId ?? '—'} · {plan.policyMode}
                  </span>
                )
              }
            />
            <CardBody className="space-y-6">
              <Input
                label="Source / Gazette Evidence Reference"
                value={evidenceReference}
                disabled={isConfirmed}
                onChange={(e) => setEvidenceReference(e.target.value)}
                placeholder="e.g. OU Memo #2025-118 / Transcript Ref"
              />

              <div className="space-y-3">
                {plan.subjects.map((subj) => {
                  const state = subjectEntries[subj.curriculumSubjectId] ?? {
                    marks: '',
                    gradeCode: '',
                    exceptionalStatus: '',
                  };
                  const applicable = subj.coveredByRelease;
                  return (
                    <div
                      key={subj.curriculumSubjectId}
                      className={`rounded-lg border border-line p-3 ${
                        !applicable ? 'opacity-60 bg-subtle/40' : ''
                      }`}
                    >
                      <div className="flex flex-wrap items-center justify-between gap-2 mb-2">
                        <div className="text-sm font-semibold">
                          {subj.subjectCode} — {subj.subjectName}
                          <span className="ml-2 text-xs font-normal text-content-secondary">
                            ({subj.unitType} · {subj.requirementType})
                          </span>
                        </div>
                        <div className="flex gap-1.5">
                          {!subj.coveredByRelease && (
                            <ResultStatusBadge status="SKIPPED" label="Outside Release Coverage" />
                          )}
                          {subj.subjectMarksRequirement === 'REQUIRED' && applicable && (
                            <ResultStatusBadge status="INFO" label="Required" />
                          )}
                        </div>
                      </div>

                      {applicable && (
                        <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                          <DecimalTextInput
                            label={`Marks ${subj.subjectMaxMarks ? `(Max ${subj.subjectMaxMarks})` : ''}`}
                            value={state.marks}
                            disabled={isConfirmed}
                            onChange={(val) =>
                              setSubjectEntries((prev) => ({
                                ...prev,
                                [subj.curriculumSubjectId]: { ...state, marks: val },
                              }))
                            }
                            placeholder="Blank = not entered, 0 = zero"
                          />
                          <Input
                            label="Grade Code"
                            value={state.gradeCode}
                            disabled={isConfirmed}
                            onChange={(e) =>
                              setSubjectEntries((prev) => ({
                                ...prev,
                                [subj.curriculumSubjectId]: { ...state, gradeCode: e.target.value },
                              }))
                            }
                          />
                          <Select
                            label="Exceptional Status"
                            value={state.exceptionalStatus}
                            disabled={isConfirmed}
                            onChange={(e) =>
                              setSubjectEntries((prev) => ({
                                ...prev,
                                [subj.curriculumSubjectId]: {
                                  ...state,
                                  exceptionalStatus: e.target.value,
                                },
                              }))
                            }
                            options={[
                              { value: '', label: 'None (Numeric / Grade)' },
                              ...plan.allowedExceptionalStatusCodes.map((s) => ({
                                value: s,
                                label: s,
                              })),
                            ]}
                          />
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>

              {plan.aggregates.length > 0 && (
                <div className="grid grid-cols-1 gap-3 sm:grid-cols-3 border-t border-line pt-4">
                  {plan.aggregates.map((agg) => (
                    <DecimalTextInput
                      key={agg.metricCode}
                      label={agg.label}
                      value={aggregateEntries[agg.metricCode] ?? ''}
                      disabled={isConfirmed || agg.requirement === 'INAPPLICABLE'}
                      onChange={(val) =>
                        setAggregateEntries((prev) => ({ ...prev, [agg.metricCode]: val }))
                      }
                    />
                  ))}
                </div>
              )}

              <div className="flex flex-wrap items-center justify-between gap-2 border-t border-line pt-4">
                <div className="flex gap-2">
                  {!isConfirmed && (
                    <Button variant="secondary" onClick={handleSaveDraft} isLoading={busy}>
                      {activeDraftId ? 'Save Draft' : 'Create Draft'}
                    </Button>
                  )}
                  {cand && !isConfirmed && (
                    <>
                      <Button variant="primary" onClick={handleGeneratePreview} isLoading={busy}>
                        Preview & Review
                      </Button>
                      <Button variant="danger" onClick={handleDiscardDraft} disabled={busy}>
                        Discard Draft
                      </Button>
                    </>
                  )}
                </div>
                {cand && (
                  <span className="text-xs text-content-secondary font-mono">
                    Candidate #{cand.id} · Rev {cand.currentRevision} · v{cand.version}
                  </span>
                )}
              </div>
            </CardBody>
          </Card>
        )}

        {candDetail && cand && (showPreview || cand.currentPreviewDigest) && (
          <Card>
            <CardHeader
              title="3. Manual Draft Preview & Staging Confirmation"
              action={
                <ResultStatusBadge
                  status={cand.confirmationBlockerCount === 0 ? 'PREVIEWED' : 'BLOCKED'}
                  label={cand.confirmationBlockerCount === 0 ? 'Staging Eligible' : 'Blocked'}
                />
              }
            />
            <CardBody className="space-y-4">
              <PreliminaryIssueList issues={candDetail.issues} />

              {!isConfirmed && cand.confirmationBlockerCount === 0 && cand.currentPreviewDigest && (
                <div className="flex flex-wrap items-center justify-between gap-2 border-t border-line pt-3">
                  <span className="font-mono text-xs text-content-secondary">
                    Idempotency Key: {idempotencyKey}
                  </span>
                  <Button
                    variant="primary"
                    onClick={handleConfirmStaging}
                    isLoading={busy || confirmMutation.isPending}
                  >
                    Confirm into Common Staging
                  </Button>
                </div>
              )}

              {candDetail.receipts.length > 0 && (
                <div className="rounded-lg border border-emerald-500/30 bg-emerald-500/5 p-3 text-xs">
                  Latest Confirmation Receipt (Rev {candDetail.receipts[0].revisionNumber}): Confirmed{' '}
                  {candDetail.receipts[0].confirmedCount}, Blocked {candDetail.receipts[0].blockedCount},
                  Skipped {candDetail.receipts[0].skippedCount}.
                </div>
              )}
            </CardBody>
          </Card>
        )}
      </div>
    </PageContainer>
  );
};
