import React, { useMemo, useState } from 'react';
import type { IssueSeverity, PreliminaryIssueView } from '@/types/results';
import { ResultStatusBadge } from './ResultStatusBadge';

interface PreliminaryIssueListProps {
  issues: PreliminaryIssueView[];
  emptyMessage?: string;
}

export const PreliminaryIssueList: React.FC<PreliminaryIssueListProps> = ({
  issues,
  emptyMessage = 'No preliminary issues recorded.',
}) => {
  const [severityFilter, setSeverityFilter] = useState<'ALL' | IssueSeverity>('ALL');

  const filtered = useMemo(() => {
    if (severityFilter === 'ALL') return issues;
    return issues.filter((i) => i.severity === severityFilter);
  }, [issues, severityFilter]);

  if (issues.length === 0) {
    return (
      <p className="rounded-lg border border-line bg-subtle/40 px-4 py-3 text-sm text-content-secondary">
        {emptyMessage}
      </p>
    );
  }

  return (
    <div className="space-y-3">
      <div className="flex flex-wrap items-center gap-2">
        {(['ALL', 'STAGING_BLOCKER', 'PHASE_08_BLOCKER', 'WARNING', 'INFO'] as const).map(
          (sev) => (
            <button
              key={sev}
              type="button"
              onClick={() => setSeverityFilter(sev)}
              className={`rounded-md border px-2.5 py-1 text-xs font-medium transition-colors ${
                severityFilter === sev
                  ? 'border-primary bg-primary/10 text-primary'
                  : 'border-line bg-surface text-content-secondary hover:text-content-primary'
              }`}
            >
              {sev === 'ALL' ? `All (${issues.length})` : sev.replace(/_/g, ' ')}
            </button>
          )
        )}
      </div>

      <div className="divide-y divide-line rounded-lg border border-line bg-surface">
        {filtered.map((issue, idx) => (
          <div key={issue.id ?? `${issue.code}-${idx}`} className="p-3 text-sm">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <ResultStatusBadge status={issue.severity} />
                <span className="font-mono text-xs font-semibold text-content-primary">
                  {issue.code}
                </span>
                {issue.blockingStaging && (
                  <span className="text-xs font-medium text-rose-600 dark:text-rose-400">
                    Blocks Staging Confirmation
                  </span>
                )}
              </div>
              <span className="text-xs text-content-secondary">
                Scope: {issue.affectedScope}
                {issue.sourceCoordinate ? ` · Coord: ${issue.sourceCoordinate}` : ''}
              </span>
            </div>
            <p className="mt-1 text-content-primary">{issue.message}</p>
          </div>
        ))}
      </div>
    </div>
  );
};
