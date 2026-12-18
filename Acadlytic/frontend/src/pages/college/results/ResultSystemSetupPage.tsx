import React, { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, Input, LoadingSpinner, Select } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import { DecimalTextInput } from '@/components/results/DecimalTextInput';
import { FeatureUnavailableState, ResultStatusBadge } from '@/components/results/ResultStatusBadge';
import {
  useAuthorities,
  useInvalidateResults,
  usePolicyDraft,
  useRegulations,
  useResultPolicies,
  useResultSetupReadiness,
} from '@/hooks/useResults';
import { notifyForm } from '@/lib/formNotifications';
import { isApiError } from '@/services/api';
import { isResultFeatureDisabledError, resultService } from '@/services/resultService';
import type {
  AssessmentComponentConfig,
  GradeScaleEntry,
  PolicyConfigurationPayload,
  PolicyDisplayPreferences,
  ResultPolicyMode,
} from '@/types/results';

const DEFAULT_CONFIG: PolicyConfigurationPayload = {
  mode: 'IMPORT_OFFICIAL',
  officialMetrics: ['SGPA', 'CGPA'],
  derivedMetrics: [],
  intermediatePrecision: 4,
  outputPrecision: 2,
  roundingMode: 'HALF_UP',
  gradeScale: [
    { gradeCode: 'O', gradePoint: '10', minPercentage: '90', maxPercentage: '100', passFlag: true },
    { gradeCode: 'A+', gradePoint: '9', minPercentage: '80', maxPercentage: '89.99', passFlag: true },
  ],
  components: [{ code: 'THEORY', name: 'Theory', maxMarks: '100', passMarks: '40', required: true }],
  exceptionalStatuses: [
    { code: 'AB', label: 'Absent', countsAsAttempt: true, blocksCalculation: true },
    { code: 'WH', label: 'Withheld', countsAsAttempt: false, blocksCalculation: true },
  ],
};

export const ResultSystemSetupPage: React.FC = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const draftIdParam = searchParams.get('draftId');
  const draftId = draftIdParam ? Number(draftIdParam) : undefined;

  const readiness = useResultSetupReadiness(draftId);
  const policies = useResultPolicies();
  const authorities = useAuthorities();
  const draftQuery = usePolicyDraft(draftId);
  const inv = useInvalidateResults();

  const [config, setConfig] = useState<PolicyConfigurationPayload>(DEFAULT_CONFIG);
  const [displayPrefs, setDisplayPrefs] = useState<PolicyDisplayPreferences>({
    displayPrecision: 2,
    showGradePoints: true,
    showPercentage: true,
  });
  const [selectedAuthorityId, setSelectedAuthorityId] = useState<number | undefined>();
  const regulations = useRegulations(selectedAuthorityId);
  const [busy, setBusy] = useState(false);
  const [newPolicyCode, setNewPolicyCode] = useState('');
  const [newPolicyName, setNewPolicyName] = useState('');

  useEffect(() => {
    const loaded = draftQuery.data ?? readiness.data?.draft;
    if (loaded) {
      setConfig({
        ...DEFAULT_CONFIG,
        ...loaded.configuration,
      });
      if (loaded.configuration.authorityId) {
        setSelectedAuthorityId(loaded.configuration.authorityId);
      }
      if (loaded.displayPreferences) {
        setDisplayPrefs(loaded.displayPreferences);
      }
    }
  }, [draftQuery.data, readiness.data?.draft]);

  if (readiness.isLoading) {
    return (
      <PageContainer title="Result System Setup">
        <div className="flex justify-center py-12">
          <LoadingSpinner />
        </div>
      </PageContainer>
    );
  }

  if (isResultFeatureDisabledError(readiness.error)) {
    return (
      <PageContainer title="Result System Setup">
        <FeatureUnavailableState />
      </PageContainer>
    );
  }

  const activeDraft = draftQuery.data ?? readiness.data?.draft;

  const handleCreatePolicyAndDraft = async () => {
    if (!newPolicyCode.trim() || !newPolicyName.trim()) {
      await notifyForm('error', 'Missing policy details', 'Enter both policy code and name.');
      return;
    }
    setBusy(true);
    try {
      const policy = await resultService.createPolicy({
        code: newPolicyCode.trim(),
        name: newPolicyName.trim(),
      });
      const draft = await resultService.createPolicyDraft(policy.id, {});
      inv.policies(policy.id);
      inv.setup();
      setSearchParams({ draftId: String(draft.id) });
      setNewPolicyCode('');
      setNewPolicyName('');
      await notifyForm('success', 'Policy draft created', `${policy.code} draft is ready to edit.`);
    } catch (err) {
      await notifyForm(
        'error',
        'Unable to create policy draft',
        isApiError(err) ? err.message : 'Unexpected error'
      );
    } finally {
      setBusy(false);
    }
  };

  const handleSaveDraft = async () => {
    if (!activeDraft) return;
    setBusy(true);
    try {
      await resultService.updatePolicyDraft(activeDraft.id, {
        expectedVersion: activeDraft.version,
        configuration: config,
        displayPreferences: displayPrefs,
      });
      inv.setup();
      await draftQuery.refetch();
      await notifyForm('success', 'Draft saved', 'Policy configuration draft saved without activating.');
    } catch (err) {
      await notifyForm(
        'error',
        'Save failed',
        isApiError(err) ? err.message : 'Please reload the draft and retry.'
      );
    } finally {
      setBusy(false);
    }
  };

  const handleValidateDraft = async () => {
    if (!activeDraft) return;
    setBusy(true);
    try {
      const validated = await resultService.validatePolicyDraft(activeDraft.id);
      inv.setup();
      await draftQuery.refetch();
      if (validated.readinessPassed) {
        await notifyForm('success', 'Draft validated', 'Configuration passed backend readiness checks.');
      } else {
        await notifyForm(
          'warning',
          'Validation issues found',
          validated.validationIssues?.join('; ') || 'Review configuration issues.'
        );
      }
    } catch (err) {
      await notifyForm(
        'error',
        'Validation failed',
        isApiError(err) ? err.message : 'Unexpected error'
      );
    } finally {
      setBusy(false);
    }
  };

  const updateGradeRow = (index: number, patch: Partial<GradeScaleEntry>) => {
    setConfig((prev) => {
      const next = [...(prev.gradeScale ?? [])];
      next[index] = { ...next[index], ...patch };
      return { ...prev, gradeScale: next };
    });
  };

  const updateComponentRow = (index: number, patch: Partial<AssessmentComponentConfig>) => {
    setConfig((prev) => {
      const next = [...(prev.components ?? [])];
      next[index] = { ...next[index], ...patch };
      return { ...prev, components: next };
    });
  };

  return (
    <PageContainer
      title="Result System Setup"
      subtitle="Configure academic authority, policy mode, grade scales, assessment components, and precision contracts. Saved drafts do not activate automatically."
      breadcrumbs={[
        { label: 'Result Management', href: '/college/results' },
        { label: 'Result System Setup' },
      ]}
    >
      <div className="space-y-6">
        {!activeDraft && (
          <Card>
            <CardHeader title="Create or Select a Policy Draft" />
            <CardBody className="space-y-4">
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                <Input
                  label="Policy Code"
                  value={newPolicyCode}
                  onChange={(e) => setNewPolicyCode(e.target.value)}
                  placeholder="e.g. OU-UG-2024"
                />
                <Input
                  label="Policy Name"
                  value={newPolicyName}
                  onChange={(e) => setNewPolicyName(e.target.value)}
                  placeholder="e.g. Affiliated UG 10-Point CBCS"
                />
                <div className="flex items-end">
                  <Button
                    variant="primary"
                    onClick={handleCreatePolicyAndDraft}
                    isLoading={busy}
                    disabled={busy}
                  >
                    Create Policy & Draft
                  </Button>
                </div>
              </div>

              {policies.data && policies.data.length > 0 && (
                <div className="pt-2 text-xs text-content-secondary">
                  Existing policies: {policies.data.map((p) => p.code).join(', ')}. Manage versions in
                  the Policy Library.
                </div>
              )}
            </CardBody>
          </Card>
        )}

        {activeDraft && (
          <>
            <Card>
              <CardHeader
                title={`Editing Draft: ${activeDraft.policyCode ?? `Policy #${activeDraft.policyId}`} (v${activeDraft.versionNumber})`}
                action={
                  <div className="flex items-center gap-2">
                    <ResultStatusBadge status={activeDraft.status} />
                    <Button variant="secondary" onClick={handleSaveDraft} isLoading={busy}>
                      Save Draft
                    </Button>
                    <Button variant="primary" onClick={handleValidateDraft} isLoading={busy}>
                      Validate Draft
                    </Button>
                  </div>
                }
              />
              <CardBody className="space-y-6">
                {activeDraft.blockedReason && (
                  <Alert variant="error" title="Blocked Configuration">
                    {activeDraft.blockedReason}
                  </Alert>
                )}

                {activeDraft.validationIssues && activeDraft.validationIssues.length > 0 && (
                  <Alert variant="warning" title="Configuration Readiness Issues">
                    <ul className="list-disc pl-5 text-sm">
                      {activeDraft.validationIssues.map((iss, i) => (
                        <li key={i}>{iss}</li>
                      ))}
                    </ul>
                  </Alert>
                )}

                <div className="grid grid-cols-1 gap-4 md:grid-cols-3">
                  <Select
                    label="Policy Mode"
                    value={config.mode}
                    onChange={(e) =>
                      setConfig((prev) => ({
                        ...prev,
                        mode: e.target.value as ResultPolicyMode,
                      }))
                    }
                    options={[
                      { value: 'IMPORT_OFFICIAL', label: 'Import Official' },
                      { value: 'CALCULATE_FROM_DATA', label: 'Calculate from Data' },
                      { value: 'IMPORT_AND_VERIFY', label: 'Import & Verify' },
                    ]}
                  />

                  <Select
                    label="Academic Authority"
                    value={selectedAuthorityId ? String(selectedAuthorityId) : ''}
                    onChange={(e) => {
                      const val = e.target.value ? Number(e.target.value) : undefined;
                      setSelectedAuthorityId(val);
                      setConfig((prev) => ({ ...prev, authorityId: val ?? null }));
                    }}
                    options={[
                      { value: '', label: 'Select authority...' },
                      ...(authorities.data ?? []).map((a) => ({
                        value: String(a.id),
                        label: `${a.code} — ${a.name} (${a.kind})`,
                      })),
                    ]}
                  />

                  <Select
                    label="Academic Regulation"
                    value={config.regulationId ? String(config.regulationId) : ''}
                    onChange={(e) =>
                      setConfig((prev) => ({
                        ...prev,
                        regulationId: e.target.value ? Number(e.target.value) : null,
                      }))
                    }
                    options={[
                      { value: '', label: 'Select regulation...' },
                      ...(regulations.data ?? []).map((r) => ({
                        value: String(r.id),
                        label: `${r.code} rev ${r.revision} — ${r.name}`,
                      })),
                    ]}
                  />
                </div>

                {/* Precision & Display Separation */}
                <div className="grid grid-cols-1 gap-4 md:grid-cols-3 rounded-lg border border-line p-4">
                  <Input
                    label="Intermediate Precision (Policy)"
                    type="number"
                    value={String(config.intermediatePrecision ?? 4)}
                    onChange={(e) =>
                      setConfig((prev) => ({
                        ...prev,
                        intermediatePrecision: Number(e.target.value) || 4,
                      }))
                    }
                  />
                  <Input
                    label="Output Precision (Policy)"
                    type="number"
                    value={String(config.outputPrecision ?? 2)}
                    onChange={(e) =>
                      setConfig((prev) => ({
                        ...prev,
                        outputPrecision: Number(e.target.value) || 2,
                      }))
                    }
                  />
                  <Input
                    label="Display Precision (UI Preference)"
                    type="number"
                    value={String(displayPrefs.displayPrecision ?? 2)}
                    onChange={(e) =>
                      setDisplayPrefs((prev) => ({
                        ...prev,
                        displayPrecision: Number(e.target.value) || 2,
                      }))
                    }
                  />
                </div>

                {/* Grade Scale (Exact DecimalText) */}
                <div className="space-y-2">
                  <div className="flex items-center justify-between">
                    <h3 className="text-sm font-semibold text-content-primary">
                      Grade-to-Point Scale (Exact Decimals)
                    </h3>
                    <Button
                      variant="secondary"
                      size="sm"
                      onClick={() =>
                        setConfig((prev) => ({
                          ...prev,
                          gradeScale: [
                            ...(prev.gradeScale ?? []),
                            {
                              gradeCode: '',
                              gradePoint: '0',
                              minPercentage: '0',
                              maxPercentage: '0',
                              passFlag: true,
                            },
                          ],
                        }))
                      }
                    >
                      Add Grade
                    </Button>
                  </div>
                  <div className="space-y-2">
                    {(config.gradeScale ?? []).map((row, idx) => (
                      <div key={idx} className="grid grid-cols-2 gap-2 sm:grid-cols-4">
                        <Input
                          label="Grade"
                          value={row.gradeCode}
                          onChange={(e) => updateGradeRow(idx, { gradeCode: e.target.value })}
                        />
                        <DecimalTextInput
                          label="Grade Point"
                          value={row.gradePoint}
                          onChange={(val) => updateGradeRow(idx, { gradePoint: val })}
                        />
                        <DecimalTextInput
                          label="Min %"
                          value={row.minPercentage ?? ''}
                          onChange={(val) => updateGradeRow(idx, { minPercentage: val })}
                        />
                        <DecimalTextInput
                          label="Max %"
                          value={row.maxPercentage ?? ''}
                          onChange={(val) => updateGradeRow(idx, { maxPercentage: val })}
                        />
                      </div>
                    ))}
                  </div>
                </div>

                {/* Assessment Components */}
                <div className="space-y-2">
                  <div className="flex items-center justify-between">
                    <h3 className="text-sm font-semibold text-content-primary">
                      Assessment Components
                    </h3>
                    <Button
                      variant="secondary"
                      size="sm"
                      onClick={() =>
                        setConfig((prev) => ({
                          ...prev,
                          components: [
                            ...(prev.components ?? []),
                            { code: '', name: '', maxMarks: '100', passMarks: '40', required: true },
                          ],
                        }))
                      }
                    >
                      Add Component
                    </Button>
                  </div>
                  <div className="space-y-2">
                    {(config.components ?? []).map((comp, idx) => (
                      <div key={idx} className="grid grid-cols-2 gap-2 sm:grid-cols-4">
                        <Input
                          label="Code"
                          value={comp.code}
                          onChange={(e) => updateComponentRow(idx, { code: e.target.value })}
                        />
                        <Input
                          label="Name"
                          value={comp.name}
                          onChange={(e) => updateComponentRow(idx, { name: e.target.value })}
                        />
                        <DecimalTextInput
                          label="Max Marks"
                          value={comp.maxMarks ?? ''}
                          onChange={(val) => updateComponentRow(idx, { maxMarks: val })}
                        />
                        <DecimalTextInput
                          label="Pass Marks"
                          value={comp.passMarks ?? ''}
                          onChange={(val) => updateComponentRow(idx, { passMarks: val })}
                        />
                      </div>
                    ))}
                  </div>
                </div>
              </CardBody>
            </Card>
          </>
        )}
      </div>
    </PageContainer>
  );
};
