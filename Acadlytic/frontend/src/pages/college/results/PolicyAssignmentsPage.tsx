import React, { useState } from 'react';
import Swal from 'sweetalert2';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, Input, LoadingSpinner, Modal, Select } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import { FeatureUnavailableState, ResultStatusBadge } from '@/components/results/ResultStatusBadge';
import { useCoursePolicyAssignments, useInvalidateResults, useResultPolicies } from '@/hooks/useResults';
import { notifyForm } from '@/lib/formNotifications';
import { isApiError } from '@/services/api';
import {
  generateIdempotencyKey,
  isResultFeatureDisabledError,
  resultService,
} from '@/services/resultService';
import { useAuthStore } from '@/stores/authStore';
import type {
  CoursePolicyAssignmentView,
  DisplayPreferenceItem,
  GovernanceOperationKind,
  PolicyImpactPreview,
} from '@/types/results';

const METRIC_OPTIONS = [
  { value: 'SGPA', label: 'SGPA' },
  { value: 'CGPA', label: 'CGPA' },
  { value: 'PERCENTAGE', label: 'Percentage' },
  { value: 'TOTAL_MARKS', label: 'Total Marks' },
  { value: 'WAM', label: 'Weighted Average Mark (WAM)' },
];

export const PolicyAssignmentsPage: React.FC = () => {
  const isOwner = useAuthStore((s) => s.user?.role === 'COLLEGE_OWNER');
  const [page, setPage] = useState(0);
  const assignments = useCoursePolicyAssignments(page, 20);
  const policies = useResultPolicies();
  const inv = useInvalidateResults();

  const [operation, setOperation] = useState<GovernanceOperationKind>('GLOBAL');
  const [draftId, setDraftId] = useState('');
  const [replaceCustomIds, setReplaceCustomIds] = useState<number[]>([]);
  const [impact, setImpact] = useState<PolicyImpactPreview | null>(null);
  const [activationReason, setActivationReason] = useState('');
  const [idempotencyKey, setIdempotencyKey] = useState(() => generateIdempotencyKey('gov'));
  const [busy, setBusy] = useState(false);

  // FG-77-07: Course Display Preferences modal state
  const [displayTarget, setDisplayTarget] = useState<CoursePolicyAssignmentView | null>(null);
  const [displayPrefs, setDisplayPrefs] = useState<DisplayPreferenceItem[]>([]);

  if (assignments.isLoading) {
    return (
      <PageContainer title="Policy Assignments">
        <div className="flex justify-center py-12">
          <LoadingSpinner />
        </div>
      </PageContainer>
    );
  }

  if (isResultFeatureDisabledError(assignments.error)) {
    return (
      <PageContainer title="Policy Assignments">
        <FeatureUnavailableState />
      </PageContainer>
    );
  }

  const courses = assignments.data?.courses.content ?? [];

  const toggleReplaceCustom = (courseId: number) => {
    setReplaceCustomIds((prev) =>
      prev.includes(courseId) ? prev.filter((id) => id !== courseId) : [...prev, courseId]
    );
  };

  const handlePreviewImpact = async () => {
    setBusy(true);
    try {
      const preview = await resultService.previewPolicyImpact({
        operation,
        draftId: draftId ? Number(draftId) : undefined,
        selections: courses.map((c) => ({
          courseId: c.courseId,
          replaceCustom: replaceCustomIds.includes(c.courseId),
          authorityScopeId: c.authorityScopeId ?? undefined,
        })),
      });
      setImpact(preview);
      setIdempotencyKey(generateIdempotencyKey('gov'));
    } catch (err) {
      await notifyForm(
        'error',
        'Impact preview failed',
        isApiError(err) ? err.message : 'Unable to compute policy impact preview.'
      );
    } finally {
      setBusy(false);
    }
  };

  const handleActivate = async () => {
    if (!impact || !isOwner) return;
    if (!activationReason.trim()) {
      await notifyForm('error', 'Reason required', 'Provide an audit reason for activation.');
      return;
    }

    const confirm = await Swal.fire({
      icon: 'warning',
      titleText: 'Confirm Policy Activation',
      text: `Operation: ${impact.operation}. Affected scopes: ${impact.affectedScopesCount}, Retained: ${impact.retainedScopesCount}, Protected custom: ${impact.protectedCustomCount}.`,
      showCancelButton: true,
      confirmButtonText: 'Activate Policy',
      cancelButtonText: 'Cancel',
    });
    if (!confirm.isConfirmed) return;

    setBusy(true);
    try {
      const receipt = await resultService.activatePolicyImpact({
        impactId: impact.impactId,
        expectedVersion: impact.expectedVersion ?? undefined,
        confirmationDigest: impact.confirmationDigest,
        confirmed: true,
        reason: activationReason.trim(),
        idempotencyKey,
      });
      setImpact(null);
      setActivationReason('');
      inv.governance();
      await notifyForm(
        'success',
        'Policy activated',
        `Receipt #${receipt.receiptId}: ${receipt.affectedScopesCount} scopes updated, ${receipt.retainedScopesCount} retained.`
      );
    } catch (err) {
      if (isApiError(err) && err.status === 409) {
        setImpact(null);
        await notifyForm(
          'warning',
          'Stale impact preview',
          'Dependencies changed since the preview was generated. Please generate a fresh impact preview.'
        );
      } else {
        await notifyForm(
          'error',
          'Activation failed',
          isApiError(err) ? err.message : 'Unexpected error'
        );
      }
    } finally {
      setBusy(false);
    }
  };

  const openDisplayModal = (course: CoursePolicyAssignmentView) => {
    setDisplayTarget(course);
    setDisplayPrefs(
      course.displayPreferences?.items?.length
        ? course.displayPreferences.items
        : [{ metricCode: 'SGPA', decimalPlaces: course.displayPreferences?.displayPrecision ?? 2 }]
    );
  };

  const handleSaveDisplayPreferences = async (clearToInherited = false) => {
    if (!displayTarget) return;
    setBusy(true);
    try {
      await resultService.updateDisplayPreferences(displayTarget.courseId, {
        expectedVersion: displayTarget.version ?? null,
        preferences: clearToInherited ? [] : displayPrefs,
      });
      setDisplayTarget(null);
      inv.governance();
      await notifyForm(
        'success',
        clearToInherited ? 'Returned to inherited display preferences' : 'Display preferences updated',
        'Display-only formatting saved without activating a policy or triggering recalculation.'
      );
    } catch (err) {
      await notifyForm(
        'error',
        isApiError(err) && err.status === 409 ? 'Stale course version' : 'Update failed',
        isApiError(err) ? err.message : 'Please reload and retry.'
      );
    } finally {
      setBusy(false);
    }
  };

  return (
    <PageContainer
      title="Policy Assignments & Governance"
      subtitle="Inspect Global Default, Inherited, Custom, Retained, and Historical policy bindings. Material activations require Owner authorization."
      breadcrumbs={[
        { label: 'Result Management', href: '/college/results' },
        { label: 'Policy Assignments' },
      ]}
    >
      <div className="space-y-6">
        <Card>
          <CardHeader title="Global Default & Impact Preview" />
          <CardBody className="space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2 rounded-lg bg-subtle px-4 py-3 text-sm">
              <div>
                <span className="font-medium text-content-secondary">Active Global Default: </span>
                <span className="font-semibold text-content-primary">
                  {assignments.data?.globalPolicyCode
                    ? `${assignments.data.globalPolicyCode} (v${assignments.data.globalPolicyVersionNumber})`
                    : 'None activated'}
                </span>
              </div>
              {!isOwner && (
                <span className="text-xs font-medium text-amber-600 dark:text-amber-400">
                  Owner role required for material policy activation
                </span>
              )}
            </div>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
              <Select
                label="Governance Operation"
                value={operation}
                onChange={(e) => setOperation(e.target.value as GovernanceOperationKind)}
                options={[
                  { value: 'GLOBAL', label: 'Global Default Activation' },
                  { value: 'CUSTOM', label: 'Course Custom Assignment' },
                  { value: 'RESTORE_INHERITANCE', label: 'Restore Global Inheritance' },
                  { value: 'HISTORICAL', label: 'Historical Effective Binding' },
                ]}
              />
              <Input
                label="Policy Draft / Version ID"
                value={draftId}
                onChange={(e) => setDraftId(e.target.value)}
                placeholder={
                  policies.data?.[0]?.latestSealedVersionId
                    ? `e.g. ${policies.data[0].latestSealedVersionId}`
                    : 'Draft or Version ID'
                }
              />
              <div className="flex items-end">
                <Button variant="primary" onClick={handlePreviewImpact} isLoading={busy}>
                  Preview Impact
                </Button>
              </div>
            </div>
          </CardBody>
        </Card>

        <Card>
          <CardHeader title="Course Policy Assignments" />
          <CardBody>
            {courses.length === 0 ? (
              <p className="text-sm text-content-secondary">No courses found for assignment.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="min-w-full divide-y divide-line text-sm">
                  <thead>
                    <tr className="text-left text-xs font-semibold text-content-secondary">
                      <th className="py-2 pr-4">Course</th>
                      <th className="py-2 pr-4">Assignment</th>
                      <th className="py-2 pr-4">Policy Binding</th>
                      <th className="py-2 pr-4">Effective / Activated</th>
                      <th className="py-2 pr-4">Replace Custom on Global Update</th>
                      <th className="py-2">Display Formatting</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-line">
                    {courses.map((c) => (
                      <tr key={c.courseId}>
                        <td className="py-2.5 pr-4 font-medium">
                          {c.courseCode} — {c.courseName}
                        </td>
                        <td className="py-2.5 pr-4">
                          <ResultStatusBadge status={c.assignmentKind} />
                        </td>
                        <td className="py-2.5 pr-4">
                          {c.policyCode
                            ? `${c.policyCode} v${c.policyVersionNumber}`
                            : c.incompatibleReason ?? 'Unassigned'}
                        </td>
                        <td className="py-2.5 pr-4 text-xs text-content-secondary">
                          {c.effectiveFrom ? `Eff: ${c.effectiveFrom}` : '—'}
                          {c.activatedAt ? ` · Act: ${new Date(c.activatedAt).toLocaleDateString()}` : ''}
                        </td>
                        <td className="py-2.5 pr-4">
                          <input
                            type="checkbox"
                            aria-label={`Replace custom for ${c.courseCode}`}
                            checked={replaceCustomIds.includes(c.courseId)}
                            disabled={c.assignmentKind !== 'CUSTOM'}
                            onChange={() => toggleReplaceCustom(c.courseId)}
                          />
                        </td>
                        <td className="py-2.5">
                          <Button
                            variant="secondary"
                            size="sm"
                            onClick={() => openDisplayModal(c)}
                          >
                            Display Preferences
                          </Button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}

            <div className="mt-4 flex justify-end gap-2">
              <Button
                variant="secondary"
                size="sm"
                disabled={page === 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
              >
                Previous
              </Button>
              <Button
                variant="secondary"
                size="sm"
                disabled={assignments.data?.courses.last ?? true}
                onClick={() => setPage((p) => p + 1)}
              >
                Next
              </Button>
            </div>
          </CardBody>
        </Card>
      </div>

      {/* Policy Impact Preview Modal */}
      <Modal
        isOpen={Boolean(impact)}
        onClose={() => setImpact(null)}
        title="Policy Impact Preview"
        size="lg"
      >
        {impact && (
          <div className="space-y-4">
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-4 text-center">
              <div className="rounded-lg border border-line p-2">
                <div className="text-lg font-bold">{impact.affectedScopesCount}</div>
                <div className="text-xs text-content-secondary">Affected</div>
              </div>
              <div className="rounded-lg border border-line p-2">
                <div className="text-lg font-bold">{impact.retainedScopesCount}</div>
                <div className="text-xs text-content-secondary">Retained</div>
              </div>
              <div className="rounded-lg border border-line p-2">
                <div className="text-lg font-bold">{impact.protectedCustomCount}</div>
                <div className="text-xs text-content-secondary">Protected Custom</div>
              </div>
              <div className="rounded-lg border border-line p-2">
                <div className="text-lg font-bold">{impact.incompatibleScopesCount}</div>
                <div className="text-xs text-content-secondary">Incompatible</div>
              </div>
            </div>

            {impact.recalculationIntent && (
              <Alert variant="info" title="Deferred Recalculation Intent">
                {impact.recalculationIntent} (Historical results are not overwritten automatically.)
              </Alert>
            )}

            <div className="max-h-48 overflow-y-auto divide-y divide-line rounded-lg border border-line text-xs">
              {impact.items.map((item) => (
                <div key={item.courseId} className="flex items-center justify-between px-3 py-2">
                  <span>
                    {item.courseCode ?? `Course #${item.courseId}`} — {item.courseName ?? ''}
                  </span>
                  <ResultStatusBadge
                    status={item.disposition === 'AFFECTED' ? 'CONFIRMED' : 'WARNING'}
                    label={item.disposition}
                  />
                </div>
              ))}
            </div>

            <Input
              label="Activation Audit Reason"
              value={activationReason}
              onChange={(e) => setActivationReason(e.target.value)}
              placeholder="Document reason for activating this policy change"
            />

            <div className="flex justify-end gap-2">
              <Button variant="secondary" onClick={() => setImpact(null)}>
                Close
              </Button>
              {isOwner && (
                <Button variant="primary" onClick={handleActivate} isLoading={busy}>
                  Activate Policy
                </Button>
              )}
            </div>
          </div>
        )}
      </Modal>

      {/* FG-77-07: Course Display Preferences Modal */}
      <Modal
        isOpen={Boolean(displayTarget)}
        onClose={() => setDisplayTarget(null)}
        title={`Display Preferences — ${displayTarget?.courseCode ?? ''}`}
        size="lg"
      >
        {displayTarget && (
          <div className="space-y-4">
            <Alert variant="info" title="Display-Only Configuration">
              Display preferences affect UI/report formatting only. They do not activate an academic
              policy, alter calculation rules, trigger recalculation, or modify historical values.
            </Alert>

            <div className="space-y-2">
              {displayPrefs.map((pref, idx) => (
                <div key={idx} className="grid grid-cols-1 gap-2 sm:grid-cols-3 items-end">
                  <Select
                    label="Display Metric"
                    value={pref.metricCode}
                    onChange={(e) => {
                      const next = [...displayPrefs];
                      next[idx] = { ...next[idx], metricCode: e.target.value };
                      setDisplayPrefs(next);
                    }}
                    options={METRIC_OPTIONS}
                  />
                  <Input
                    label="Decimal Places (0-10)"
                    type="number"
                    min={0}
                    max={10}
                    value={String(pref.decimalPlaces)}
                    onChange={(e) => {
                      const next = [...displayPrefs];
                      next[idx] = {
                        ...next[idx],
                        decimalPlaces: Math.min(10, Math.max(0, Number(e.target.value) || 0)),
                      };
                      setDisplayPrefs(next);
                    }}
                  />
                  <Button
                    variant="secondary"
                    size="sm"
                    onClick={() => setDisplayPrefs((prev) => prev.filter((_, i) => i !== idx))}
                  >
                    Remove
                  </Button>
                </div>
              ))}
              <Button
                variant="secondary"
                size="sm"
                onClick={() =>
                  setDisplayPrefs((prev) => [...prev, { metricCode: 'CGPA', decimalPlaces: 2 }])
                }
              >
                Add Metric Override
              </Button>
            </div>

            <div className="flex flex-wrap justify-between gap-2 pt-2 border-t border-line">
              <Button
                variant="secondary"
                onClick={() => handleSaveDisplayPreferences(true)}
                disabled={busy}
              >
                Restore Inherited Display
              </Button>
              <div className="flex gap-2">
                <Button variant="secondary" onClick={() => setDisplayTarget(null)} disabled={busy}>
                  Cancel
                </Button>
                <Button
                  variant="primary"
                  onClick={() => handleSaveDisplayPreferences(false)}
                  isLoading={busy}
                >
                  Save Display Preferences
                </Button>
              </div>
            </div>
          </div>
        )}
      </Modal>
    </PageContainer>
  );
};
