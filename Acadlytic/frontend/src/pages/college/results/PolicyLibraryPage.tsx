import React, { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, Input, LoadingSpinner } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import { FeatureUnavailableState, ResultStatusBadge } from '@/components/results/ResultStatusBadge';
import { useInvalidateResults, usePolicyVersions, useResultPolicies } from '@/hooks/useResults';
import { notifyForm } from '@/lib/formNotifications';
import { isApiError } from '@/services/api';
import { isResultFeatureDisabledError, resultService } from '@/services/resultService';
import type { PolicyComparisonView } from '@/types/results';

export const PolicyLibraryPage: React.FC = () => {
  const { policyId } = useParams();
  const navigate = useNavigate();
  const policies = useResultPolicies();
  const selectedId = policyId ? Number(policyId) : policies.data?.[0]?.id;
  const versions = usePolicyVersions(selectedId);
  const inv = useInvalidateResults();

  const [code, setCode] = useState('');
  const [name, setName] = useState('');
  const [busy, setBusy] = useState(false);
  const [compareBefore, setCompareBefore] = useState<number | ''>('');
  const [compareAfter, setCompareAfter] = useState<number | ''>('');
  const [comparison, setComparison] = useState<PolicyComparisonView | null>(null);

  if (policies.isLoading) {
    return (
      <PageContainer title="Policy Library">
        <div className="flex justify-center py-12">
          <LoadingSpinner />
        </div>
      </PageContainer>
    );
  }

  if (isResultFeatureDisabledError(policies.error)) {
    return (
      <PageContainer title="Policy Library">
        <FeatureUnavailableState />
      </PageContainer>
    );
  }

  const handleCreatePolicy = async () => {
    if (!code.trim() || !name.trim()) return;
    setBusy(true);
    try {
      const created = await resultService.createPolicy({ code: code.trim(), name: name.trim() });
      inv.policies(created.id);
      setCode('');
      setName('');
      await notifyForm('success', 'Policy created', `${created.code} added to Policy Library.`);
    } catch (err) {
      await notifyForm('error', 'Failed to create policy', isApiError(err) ? err.message : 'Error');
    } finally {
      setBusy(false);
    }
  };

  const handleCreateDraft = async (sourceVersionId?: number, sourceExpectedVersion?: number) => {
    if (!selectedId) return;
    setBusy(true);
    try {
      const draft = await resultService.createPolicyDraft(selectedId, {
        sourceVersionId,
        sourceExpectedVersion,
      });
      inv.policies(selectedId);
      navigate(`/college/results/setup?draftId=${draft.id}`);
    } catch (err) {
      await notifyForm('error', 'Could not create draft', isApiError(err) ? err.message : 'Error');
    } finally {
      setBusy(false);
    }
  };

  const handleCompare = async () => {
    if (!compareBefore || !compareAfter) return;
    setBusy(true);
    try {
      const res = await resultService.comparePolicies(Number(compareBefore), Number(compareAfter));
      setComparison(res);
    } catch (err) {
      await notifyForm('error', 'Comparison failed', isApiError(err) ? err.message : 'Error');
    } finally {
      setBusy(false);
    }
  };

  return (
    <PageContainer
      title="Policy Library"
      subtitle="Manage versioned result policies. Sealed versions are immutable and read-only."
      breadcrumbs={[
        { label: 'Result Management', href: '/college/results' },
        { label: 'Policy Library' },
      ]}
    >
      <div className="space-y-6">
        <Card>
          <CardHeader title="Create New Policy Identity" />
          <CardBody className="grid grid-cols-1 gap-3 sm:grid-cols-3">
            <Input
              label="Code"
              value={code}
              onChange={(e) => setCode(e.target.value)}
              placeholder="e.g. CBCS-2025"
            />
            <Input
              label="Name"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="e.g. CBCS Standard Policy"
            />
            <div className="flex items-end">
              <Button variant="primary" onClick={handleCreatePolicy} isLoading={busy}>
                Create Policy
              </Button>
            </div>
          </CardBody>
        </Card>

        <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
          <Card>
            <CardHeader title="Policies" />
            <CardBody className="space-y-2">
              {policies.data?.length ? (
                policies.data.map((p) => (
                  <Link
                    key={p.id}
                    to={`/college/results/policies/${p.id}`}
                    className={`block rounded-lg border px-3 py-2 text-sm transition-colors ${
                      p.id === selectedId
                        ? 'border-primary bg-primary/10 text-primary font-semibold'
                        : 'border-line hover:bg-subtle'
                    }`}
                  >
                    <div>{p.code}</div>
                    <div className="text-xs text-content-secondary">{p.name}</div>
                  </Link>
                ))
              ) : (
                <p className="text-sm text-content-secondary">No policies created yet.</p>
              )}
            </CardBody>
          </Card>

          <Card className="lg:col-span-2">
            <CardHeader
              title="Version History"
              action={
                selectedId ? (
                  <Button
                    variant="secondary"
                    size="sm"
                    onClick={() => handleCreateDraft()}
                    disabled={busy}
                  >
                    New Blank Draft
                  </Button>
                ) : undefined
              }
            />
            <CardBody className="space-y-4">
              {versions.data?.length ? (
                <div className="divide-y divide-line rounded-lg border border-line">
                  {versions.data.map((v) => (
                    <div
                      key={v.id}
                      className="flex flex-wrap items-center justify-between gap-3 p-3 text-sm"
                    >
                      <div>
                        <div className="flex items-center gap-2">
                          <span className="font-semibold">Version {v.versionNumber}</span>
                          <ResultStatusBadge status={v.status} />
                          <span className="text-xs text-content-secondary">
                            Mode: {v.configuration.mode}
                          </span>
                        </div>
                        {v.blockedReason && (
                          <Alert variant="error" className="mt-2">
                            Blocked rule: {v.blockedReason}
                          </Alert>
                        )}
                      </div>
                      <div className="flex items-center gap-2">
                        {v.status === 'DRAFT' ? (
                          <Link
                            to={`/college/results/setup?draftId=${v.id}`}
                            className="rounded-md bg-primary px-2.5 py-1 text-xs font-medium text-white"
                          >
                            Edit Draft
                          </Link>
                        ) : (
                          <>
                            <span className="text-xs text-content-secondary">Read-only (Sealed)</span>
                            <Button
                              variant="secondary"
                              size="sm"
                              onClick={() => handleCreateDraft(v.id, v.version)}
                              disabled={busy}
                            >
                              Copy to Draft
                            </Button>
                          </>
                        )}
                      </div>
                    </div>
                  ))}
                </div>
              ) : (
                <p className="text-sm text-content-secondary">Select a policy to inspect versions.</p>
              )}

              {versions.data && versions.data.length >= 2 && (
                <div className="rounded-lg border border-line p-3 space-y-3">
                  <div className="text-xs font-semibold text-content-primary">Compare Versions</div>
                  <div className="flex flex-wrap items-center gap-2">
                    <select
                      aria-label="Before Version"
                      value={compareBefore}
                      onChange={(e) => setCompareBefore(Number(e.target.value) || '')}
                      className="rounded-md border border-line bg-surface px-2 py-1 text-xs"
                    >
                      <option value="">Before...</option>
                      {versions.data.map((v) => (
                        <option key={v.id} value={v.id}>
                          v{v.versionNumber} ({v.status})
                        </option>
                      ))}
                    </select>
                    <select
                      aria-label="After Version"
                      value={compareAfter}
                      onChange={(e) => setCompareAfter(Number(e.target.value) || '')}
                      className="rounded-md border border-line bg-surface px-2 py-1 text-xs"
                    >
                      <option value="">After...</option>
                      {versions.data.map((v) => (
                        <option key={v.id} value={v.id}>
                          v{v.versionNumber} ({v.status})
                        </option>
                      ))}
                    </select>
                    <Button variant="secondary" size="sm" onClick={handleCompare} disabled={busy}>
                      Compare
                    </Button>
                  </div>
                  {comparison && (
                    <pre className="max-h-40 overflow-auto rounded bg-subtle p-2 text-xs">
                      {JSON.stringify(comparison.differences, null, 2)}
                    </pre>
                  )}
                </div>
              )}
            </CardBody>
          </Card>
        </div>
      </div>
    </PageContainer>
  );
};
