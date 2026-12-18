import React, { useMemo, useState } from 'react';
import { PageContainer } from '@/components/layout/PageContainer';
import { Button, Input, LoadingSpinner } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import { FeatureUnavailableState, ResultStatusBadge } from '@/components/results/ResultStatusBadge';
import { useGovernanceAuditEvents } from '@/hooks/useResults';
import { isResultFeatureDisabledError } from '@/services/resultService';

export const GovernanceAuditPage: React.FC = () => {
  const [page, setPage] = useState(0);
  const [eventFilter, setEventFilter] = useState('');
  const audit = useGovernanceAuditEvents(page, 25);

  const filtered = useMemo(() => {
    const items = audit.data?.content ?? [];
    if (!eventFilter.trim()) return items;
    const q = eventFilter.trim().toLowerCase();
    return items.filter(
      (ev) =>
        ev.eventType.toLowerCase().includes(q) ||
        (ev.targetType ?? '').toLowerCase().includes(q) ||
        (ev.actorEmail ?? '').toLowerCase().includes(q)
    );
  }, [audit.data?.content, eventFilter]);

  if (audit.isLoading) {
    return (
      <PageContainer title="Governance Audit">
        <div className="flex justify-center py-12">
          <LoadingSpinner />
        </div>
      </PageContainer>
    );
  }

  if (isResultFeatureDisabledError(audit.error)) {
    return (
      <PageContainer title="Governance Audit">
        <FeatureUnavailableState />
      </PageContainer>
    );
  }

  return (
    <PageContainer
      title="Governance & Staging Audit"
      subtitle="Immutable audit trail for policy activations, staging confirmations, and evidence holds. Raw marks and student PII are excluded."
      breadcrumbs={[
        { label: 'Result Management', href: '/college/results' },
        { label: 'Governance Audit' },
      ]}
    >
      <Card>
        <CardHeader
          title="Audit Events"
          action={
            <div className="w-64">
              <Input
                value={eventFilter}
                onChange={(e) => setEventFilter(e.target.value)}
                placeholder="Filter by event, target, or actor..."
                aria-label="Filter audit events"
              />
            </div>
          }
        />
        <CardBody>
          {filtered.length === 0 ? (
            <p className="text-sm text-content-secondary">No matching governance audit events.</p>
          ) : (
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-line text-sm">
                <thead>
                  <tr className="text-left text-xs font-semibold text-content-secondary">
                    <th className="py-2 pr-4">Timestamp</th>
                    <th className="py-2 pr-4">Event Type</th>
                    <th className="py-2 pr-4">Actor</th>
                    <th className="py-2 pr-4">Target / Version</th>
                    <th className="py-2 pr-4">Outcome</th>
                    <th className="py-2">Reason / Evidence</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {filtered.map((ev) => (
                    <tr key={ev.id}>
                      <td className="py-2.5 pr-4 text-xs text-content-secondary whitespace-nowrap">
                        {new Date(ev.occurredAt).toLocaleString()}
                      </td>
                      <td className="py-2.5 pr-4 font-mono text-xs font-semibold">
                        {ev.eventType}
                      </td>
                      <td className="py-2.5 pr-4 text-xs">
                        {ev.actorEmail ?? `User #${ev.actorId ?? '—'}`}
                        {ev.actorRole ? ` (${ev.actorRole})` : ''}
                      </td>
                      <td className="py-2.5 pr-4 text-xs">
                        {ev.targetType ?? '—'} {ev.targetId ? `#${ev.targetId}` : ''}
                        {ev.versionNumber != null ? ` · v${ev.versionNumber}` : ''}
                      </td>
                      <td className="py-2.5 pr-4">
                        <ResultStatusBadge
                          status={ev.outcome === 'SUCCESS' ? 'CONFIRMED' : 'WARNING'}
                          label={ev.outcome}
                        />
                      </td>
                      <td className="py-2.5 text-xs text-content-secondary">{ev.reason ?? '—'}</td>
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
              disabled={audit.data?.last ?? true}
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
