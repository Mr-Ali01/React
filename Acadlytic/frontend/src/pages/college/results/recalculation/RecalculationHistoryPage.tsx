import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { History } from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, LoadingSpinner } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import {
  FeatureUnavailableState,
  ResultStatusBadge,
} from '@/components/results/ResultStatusBadge';
import { useRecalculationRuns } from '@/hooks/useResultRecalculation';
import { isApiError } from '@/services/api';
import { isResultFeatureDisabledError } from '@/services/resultService';
import { useAuthStore } from '@/stores/authStore';

const PAGE_SIZE = 20;

function formatUtcTimestamp(iso?: string | null): string {
  if (!iso) return '—';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  return d.toLocaleString(undefined, {
    dateStyle: 'medium',
    timeStyle: 'short',
  });
}

export const RecalculationHistoryPage: React.FC = () => {
  const isOwner = useAuthStore((s) => s.user?.role === 'COLLEGE_OWNER');
  const [page, setPage] = useState(0);
  const runsQuery = useRecalculationRuns(page, PAGE_SIZE);

  if (runsQuery.isLoading) {
    return (
      <PageContainer
        title="Recalculation History"
        breadcrumbs={[
          { label: 'Historical Recalculation', href: '/college/results/recalculation/intents' },
          { label: 'Recalculation History' },
        ]}
      >
        <div className="flex justify-center py-12">
          <LoadingSpinner />
        </div>
      </PageContainer>
    );
  }

  if (isResultFeatureDisabledError(runsQuery.error)) {
    return (
      <PageContainer
        title="Recalculation History"
        breadcrumbs={[
          { label: 'Historical Recalculation', href: '/college/results/recalculation/intents' },
          { label: 'Recalculation History' },
        ]}
      >
        <FeatureUnavailableState
          title="Historical Recalculation Not Enabled"
          detail="Phase 09 historical recalculation endpoints (app.results.processing.enabled) are currently disabled."
        />
      </PageContainer>
    );
  }

  if (isApiError(runsQuery.error) && runsQuery.error.status === 403) {
    return (
      <PageContainer title="Recalculation History">
        <Alert variant="error" title="Access Denied">
          <p className="text-sm">
            You are not authorized to view tenant historical recalculation history.
          </p>
        </Alert>
      </PageContainer>
    );
  }

  if (runsQuery.isError || !runsQuery.data) {
    return (
      <PageContainer title="Recalculation History">
        <Alert variant="error" title="Unable to Load Recalculation History">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-sm">
              {runsQuery.error instanceof Error
                ? runsQuery.error.message
                : 'Unable to load recalculation history.'}
            </p>
            <Button variant="secondary" size="sm" onClick={() => runsQuery.refetch()}>
              Retry
            </Button>
          </div>
        </Alert>
      </PageContainer>
    );
  }

  const { items, totalElements } = runsQuery.data;
  const totalPages = totalElements > 0 ? Math.ceil(totalElements / PAGE_SIZE) : 1;
  const startIndex = totalElements === 0 ? 0 : page * PAGE_SIZE + 1;
  const endIndex = Math.min((page + 1) * PAGE_SIZE, totalElements);

  return (
    <PageContainer
      title="Recalculation History"
      subtitle="Read-only audit log of historical recalculation runs (PREVIEWED, CONFIRMED, FAILED)."
      breadcrumbs={[
        { label: 'Historical Recalculation', href: '/college/results/recalculation/intents' },
        { label: 'Recalculation History' },
      ]}
      actions={
        <div className="flex gap-2">
          <Link to="/college/results/recalculation/intents">
            <Button variant="secondary">Recalculation Intents</Button>
          </Link>
          {isOwner && (
            <Link to="/college/results/recalculation/preview">
              <Button variant="primary">Open Impact Preview</Button>
            </Link>
          )}
        </div>
      }
    >
      <Card>
        <CardHeader title="Recalculation Runs" />
        <CardBody className="space-y-4">
          {items.length === 0 ? (
            <div className="rounded-lg border border-dashed border-line py-10 text-center">
              <History className="mx-auto h-8 w-8 text-content-secondary opacity-60" />
              <p className="mt-2 text-sm font-medium text-content-primary">
                No historical recalculation runs recorded
              </p>
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-line text-sm">
                <thead className="bg-subtle">
                  <tr>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Run ID
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Intent / Scope
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Actor
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Reason
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Status
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Timestamp
                    </th>
                    <th className="px-3 py-2 text-right text-xs font-semibold text-content-secondary">
                      Action
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {items.map((run) => (
                    <tr key={run.id} className="hover:bg-subtle/40">
                      <td className="px-3 py-2.5 font-mono text-xs font-semibold text-primary">
                        <Link
                          to={`/college/results/recalculation/history/${run.id}`}
                          className="hover:underline"
                        >
                          RUN-{run.id}
                        </Link>
                      </td>
                      <td className="px-3 py-2.5 font-mono text-xs text-content-secondary">
                        {run.intentId ? `INT-${run.intentId}` : 'Historical Policy'}
                      </td>
                      <td className="px-3 py-2.5 font-mono text-xs text-content-secondary">
                        User #{run.actorUserId}
                      </td>
                      <td className="px-3 py-2.5 max-w-xs truncate text-content-primary">
                        {run.reason}
                      </td>
                      <td className="px-3 py-2.5">
                        <ResultStatusBadge status={run.status} />
                      </td>
                      <td className="px-3 py-2.5 text-xs text-content-secondary">
                        {formatUtcTimestamp(run.confirmedAt ?? run.createdAt)}
                      </td>
                      <td className="px-3 py-2.5 text-right">
                        <Link
                          to={`/college/results/recalculation/history/${run.id}`}
                          className="text-xs font-semibold text-primary hover:underline"
                        >
                          View Details
                        </Link>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line pt-3 text-xs text-content-secondary">
            <span>
              {startIndex}–{endIndex} of {totalElements}
            </span>
            <div className="flex items-center gap-2">
              <Button
                variant="secondary"
                size="sm"
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                disabled={page === 0}
              >
                Previous
              </Button>
              <span className="px-2 font-medium text-content-primary">
                Page {page + 1} of {totalPages}
              </span>
              <Button
                variant="secondary"
                size="sm"
                onClick={() => setPage((p) => p + 1)}
                disabled={page + 1 >= totalPages}
              >
                Next
              </Button>
            </div>
          </div>
        </CardBody>
      </Card>
    </PageContainer>
  );
};
