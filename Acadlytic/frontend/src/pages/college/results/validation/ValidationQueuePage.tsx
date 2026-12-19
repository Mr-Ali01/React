import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { PageContainer } from '@/components/layout/PageContainer';
import { Button, Input, LoadingSpinner, Select } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import { FeatureUnavailableState } from '@/components/results/ResultStatusBadge';
import { useValidationIssues } from '@/hooks/useResultValidation';
import { isResultFeatureDisabledError } from '@/services/resultService';
import type { ValidationIssueSeverity } from '@/types/resultValidation';

export function severityBadgeClass(severity: ValidationIssueSeverity, warningKind?: string | null): string {
  if (severity === 'BLOCKING') return 'bg-rose-100 text-rose-800';
  if (severity === 'WARNING') {
    return warningKind === 'ACK_REQUIRED'
      ? 'bg-amber-100 text-amber-800'
      : 'bg-sky-100 text-sky-800';
  }
  return 'bg-slate-100 text-slate-700';
}

export const ValidationQueuePage: React.FC = () => {
  const [severity, setSeverity] = useState<string>('');
  const [issueCode, setIssueCode] = useState('');
  const [candidateIdText, setCandidateIdText] = useState('');
  const [partitionKey, setPartitionKey] = useState('');
  const [currentOnly, setCurrentOnly] = useState(true);
  const [page, setPage] = useState(0);

  const parsedCandId = Number(candidateIdText);
  const issues = useValidationIssues({
    severity: (severity || undefined) as ValidationIssueSeverity | undefined,
    issueCode: issueCode.trim() || undefined,
    candidateId: Number.isInteger(parsedCandId) && parsedCandId > 0 ? parsedCandId : undefined,
    partitionKey: partitionKey.trim() || undefined,
    currentOnly,
    page,
    size: 20,
  });

  if (isResultFeatureDisabledError(issues.error)) {
    return (
      <PageContainer title="Validation Queue">
        <FeatureUnavailableState />
      </PageContainer>
    );
  }

  return (
    <PageContainer
      title="Validation Queue"
      subtitle="Review blocking issues, policy-defined ACK_REQUIRED warnings, and historical validation findings across confirmed partitions."
      breadcrumbs={[
        { label: 'Result Management', href: '/college/results' },
        { label: 'Validation & Correction', href: '/college/results/validation' },
        { label: 'Validation Queue' },
      ]}
      actions={
        <Link to="/college/results/validation/bulk">
          <Button variant="primary">Open Bulk Correction Grid</Button>
        </Link>
      }
    >
      <div className="space-y-6">
        <Card>
          <CardHeader title="Filter Issues" />
          <CardBody>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-5">
              <div>
                <label className="mb-1 block text-xs font-semibold text-content-secondary">
                  Severity
                </label>
                <Select
                  value={severity}
                  onChange={(e) => {
                    setSeverity(e.target.value);
                    setPage(0);
                  }}
                  options={[
                    { value: '', label: 'All severities' },
                    { value: 'BLOCKING', label: 'BLOCKING' },
                    { value: 'WARNING', label: 'WARNING' },
                    { value: 'INFORMATION', label: 'INFORMATION' },
                  ]}
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-semibold text-content-secondary">
                  Issue Code
                </label>
                <Input
                  value={issueCode}
                  onChange={(e) => {
                    setIssueCode(e.target.value);
                    setPage(0);
                  }}
                  placeholder="e.g. VAL_MARKS_EXCEEDS_MAX"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-semibold text-content-secondary">
                  Candidate ID
                </label>
                <Input
                  value={candidateIdText}
                  onChange={(e) => {
                    setCandidateIdText(e.target.value);
                    setPage(0);
                  }}
                  placeholder="Candidate ID"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-semibold text-content-secondary">
                  Partition Key
                </label>
                <Input
                  value={partitionKey}
                  onChange={(e) => {
                    setPartitionKey(e.target.value);
                    setPage(0);
                  }}
                  placeholder="e.g. PART-A"
                />
              </div>
              <div className="flex items-end gap-2">
                <label className="flex items-center gap-2 text-xs font-medium text-content-primary">
                  <input
                    type="checkbox"
                    checked={currentOnly}
                    onChange={(e) => {
                      setCurrentOnly(e.target.checked);
                      setPage(0);
                    }}
                  />
                  Current run only
                </label>
              </div>
            </div>
          </CardBody>
        </Card>

        <Card>
          <CardHeader
            title="Validation Issues"
            subtitle={
              issues.data
                ? `Showing ${issues.data.items.length} of ${issues.data.totalElements} issue(s)`
                : undefined
            }
          />
          <CardBody>
            {issues.isLoading ? (
              <div className="flex justify-center py-10">
                <LoadingSpinner />
              </div>
            ) : !issues.data || issues.data.items.length === 0 ? (
              <p className="py-8 text-center text-sm text-content-secondary">
                No validation issues match the selected filters.
              </p>
            ) : (
              <>
                <div className="overflow-x-auto">
                  <table className="min-w-full divide-y divide-line text-sm">
                    <thead className="bg-subtle">
                      <tr>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Candidate / Partition</th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Issue Code</th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Severity / Kind</th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Scope</th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Message</th>
                        <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">Run Status</th>
                        <th className="px-3 py-2 text-right text-xs font-semibold text-content-secondary">Action</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-line">
                      {issues.data.items.map((item) => (
                        <tr key={item.issue.id}>
                          <td className="px-3 py-2 font-medium text-content-primary">
                            C-{item.issue.candidateId} · {item.issue.partitionKey}
                          </td>
                          <td className="px-3 py-2 font-mono text-xs text-content-primary">
                            {item.issue.issueCode}
                          </td>
                          <td className="px-3 py-2">
                            <span
                              className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-semibold ${severityBadgeClass(
                                item.issue.severity,
                                item.issue.warningKind
                              )}`}
                            >
                              {item.issue.warningKind ?? item.issue.severity}
                            </span>
                          </td>
                          <td className="px-3 py-2 text-xs text-content-secondary">
                            {item.issue.affectedScope}
                          </td>
                          <td className="px-3 py-2 text-content-secondary">
                            {item.issue.message}
                          </td>
                          <td className="px-3 py-2 text-xs">
                            {item.currentRun ? (
                              <span className="font-semibold text-content-primary">Current</span>
                            ) : (
                              <span className="text-content-secondary">Historical</span>
                            )}
                          </td>
                          <td className="px-3 py-2 text-right">
                            <Link
                              to={`/college/results/validation/candidates/${item.issue.candidateId}/partitions/${encodeURIComponent(item.issue.partitionKey)}`}
                              className="text-xs font-semibold text-primary hover:underline"
                            >
                              Resolve / Inspect
                            </Link>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
                {Math.ceil(issues.data.totalElements / issues.data.size) > 1 && (
                  <div className="mt-4 flex items-center justify-between">
                    <Button
                      variant="secondary"
                      size="sm"
                      disabled={page === 0}
                      onClick={() => setPage((p) => Math.max(0, p - 1))}
                    >
                      Previous
                    </Button>
                    <span className="text-xs text-content-secondary">
                      Page {page + 1} of {Math.ceil(issues.data.totalElements / issues.data.size)}
                    </span>
                    <Button
                      variant="secondary"
                      size="sm"
                      disabled={page + 1 >= Math.ceil(issues.data.totalElements / issues.data.size)}
                      onClick={() => setPage((p) => p + 1)}
                    >
                      Next
                    </Button>
                  </div>
                )}
              </>
            )}
          </CardBody>
        </Card>
      </div>
    </PageContainer>
  );
};
