import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { PageContainer } from '@/components/layout/PageContainer';
import { Button, LoadingSpinner, Select } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import { FeatureUnavailableState, ResultStatusBadge } from '@/components/results/ResultStatusBadge';
import { useResultCandidates } from '@/hooks/useResults';
import { isResultFeatureDisabledError } from '@/services/resultService';

export const DraftsAndStagedPage: React.FC = () => {
  const [stateFilter, setStateFilter] = useState('');
  const [page, setPage] = useState(0);
  const candidates = useResultCandidates({
    state: stateFilter || undefined,
    page,
    size: 20,
  });

  if (candidates.isLoading) {
    return (
      <PageContainer title="Drafts & Staged Results">
        <div className="flex justify-center py-12">
          <LoadingSpinner />
        </div>
      </PageContainer>
    );
  }

  if (isResultFeatureDisabledError(candidates.error)) {
    return (
      <PageContainer title="Drafts & Staged Results">
        <FeatureUnavailableState />
      </PageContainer>
    );
  }

  return (
    <PageContainer
      title="Drafts & Staged Results"
      subtitle="Unified review queue for spreadsheet-origin and manual-origin candidates. Staged evidence awaits Phase 08 academic validation."
      breadcrumbs={[
        { label: 'Result Management', href: '/college/results' },
        { label: 'Drafts & Staged Results' },
      ]}
    >
      <Card>
        <CardHeader
          title="Result Candidates"
          action={
            <div className="w-52">
              <Select
                aria-label="Filter by candidate state"
                value={stateFilter}
                onChange={(e) => {
                  setStateFilter(e.target.value);
                  setPage(0);
                }}
                options={[
                  { value: '', label: 'All States' },
                  { value: 'DRAFT', label: 'Draft' },
                  { value: 'PREVIEWED', label: 'Previewed' },
                  { value: 'PARTIALLY_CONFIRMED', label: 'Partially Confirmed' },
                  { value: 'CONFIRMED', label: 'Confirmed' },
                  { value: 'DISCARDED', label: 'Discarded' },
                ]}
              />
            </div>
          }
        />
        <CardBody>
          {candidates.data?.content.length ? (
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-line text-sm">
                <thead>
                  <tr className="text-left text-xs font-semibold text-content-secondary">
                    <th className="py-2 pr-4">Candidate</th>
                    <th className="py-2 pr-4">Origin</th>
                    <th className="py-2 pr-4">Student / Hall Ticket</th>
                    <th className="py-2 pr-4">State</th>
                    <th className="py-2 pr-4">Issues</th>
                    <th className="py-2">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {candidates.data.content.map((c) => (
                    <tr key={c.id}>
                      <td className="py-2.5 pr-4 font-mono text-xs">
                        #{c.id} (rev {c.currentRevision})
                      </td>
                      <td className="py-2.5 pr-4">
                        <ResultStatusBadge status="INFO" label={c.sourceKind} />
                      </td>
                      <td className="py-2.5 pr-4 font-mono text-xs">
                        {c.provisionalKey ?? `Enrollment #${c.enrollmentId ?? '—'}`}
                      </td>
                      <td className="py-2.5 pr-4">
                        <ResultStatusBadge status={c.lifecycleState} />
                      </td>
                      <td className="py-2.5 pr-4 text-xs text-content-secondary">
                        {c.confirmationBlockerCount} staging · {c.phase08BlockerCount} phase-08
                      </td>
                      <td className="py-2.5 flex gap-2">
                        <Link
                          to={`/college/results/candidates/${c.id}`}
                          className="rounded border border-line px-2.5 py-1 text-xs font-medium hover:bg-subtle"
                        >
                          Inspect
                        </Link>
                        {c.sourceKind === 'MANUAL' &&
                          c.lifecycleState !== 'CONFIRMED' &&
                          c.lifecycleState !== 'DISCARDED' && (
                            <Link
                              to={`/college/results/manual-entry?draftId=${c.id}`}
                              className="rounded bg-primary px-2.5 py-1 text-xs font-medium text-white"
                            >
                              Resume
                            </Link>
                          )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <p className="text-sm text-content-secondary">No staging candidates match this filter.</p>
          )}

          <div className="mt-4 flex justify-end gap-2">
            <Button variant="secondary" size="sm" disabled={page === 0} onClick={() => setPage((p) => p - 1)}>
              Previous
            </Button>
            <Button
              variant="secondary"
              size="sm"
              disabled={candidates.data?.last ?? true}
              onClick={() => setPage((p) => p + 1)}
            >
              Next
            </Button>
          </div>
        </CardBody>
      </Card>
    </PageContainer>
  );
};
