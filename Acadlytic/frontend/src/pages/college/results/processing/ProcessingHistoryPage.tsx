import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { ClipboardCheck } from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, LoadingSpinner } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import {
  FeatureUnavailableState,
  ResultStatusBadge,
} from '@/components/results/ResultStatusBadge';
import { useProcessingRequests } from '@/hooks/useResultProcessing';
import { isApiError } from '@/services/api';
import { isResultFeatureDisabledError } from '@/services/resultService';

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

export const ProcessingHistoryPage: React.FC = () => {
  const [page, setPage] = useState(0);
  const requestsQuery = useProcessingRequests(page, PAGE_SIZE);

  if (requestsQuery.isLoading) {
    return (
      <PageContainer
        title="Processing History"
        breadcrumbs={[
          { label: 'Result Processing', href: '/college/results/processing' },
          { label: 'Processing History' },
        ]}
      >
        <div className="flex justify-center py-12">
          <LoadingSpinner />
        </div>
      </PageContainer>
    );
  }

  if (isResultFeatureDisabledError(requestsQuery.error)) {
    return (
      <PageContainer
        title="Processing History"
        breadcrumbs={[
          { label: 'Result Processing', href: '/college/results/processing' },
          { label: 'Processing History' },
        ]}
      >
        <FeatureUnavailableState
          title="Result Processing Not Enabled"
          detail="Phase 09 result processing endpoints (app.results.processing.enabled) are currently disabled."
        />
      </PageContainer>
    );
  }

  if (isApiError(requestsQuery.error) && requestsQuery.error.status === 403) {
    return (
      <PageContainer
        title="Processing History"
        breadcrumbs={[
          { label: 'Result Processing', href: '/college/results/processing' },
          { label: 'Processing History' },
        ]}
      >
        <Alert variant="error" title="Access Denied">
          <p className="text-sm">
            You are not authorized to view tenant result processing history. Only approved College
            Owners and College Administrators may access processing receipts.
          </p>
        </Alert>
      </PageContainer>
    );
  }

  if (requestsQuery.isError || !requestsQuery.data) {
    return (
      <PageContainer
        title="Processing History"
        breadcrumbs={[
          { label: 'Result Processing', href: '/college/results/processing' },
          { label: 'Processing History' },
        ]}
      >
        <Alert variant="error" title="Unable to Load Processing History">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-sm">
              {requestsQuery.error instanceof Error
                ? requestsQuery.error.message
                : 'Unable to load processing request history.'}
            </p>
            <Button variant="secondary" size="sm" onClick={() => requestsQuery.refetch()}>
              Retry
            </Button>
          </div>
        </Alert>
      </PageContainer>
    );
  }

  const { items, totalElements } = requestsQuery.data;
  const totalPages = totalElements > 0 ? Math.ceil(totalElements / PAGE_SIZE) : 1;
  const startIndex = totalElements === 0 ? 0 : page * PAGE_SIZE + 1;
  const endIndex = Math.min((page + 1) * PAGE_SIZE, totalElements);

  return (
    <PageContainer
      title="Processing History"
      subtitle="View paginated authoritative result processing requests and open individual processing receipts."
      breadcrumbs={[
        { label: 'Result Processing', href: '/college/results/processing' },
        { label: 'Processing History' },
      ]}
      actions={
        <Link to="/college/results/processing/queue">
          <Button variant="primary">Open Processing Queue</Button>
        </Link>
      }
    >
      <Card>
        <CardHeader
          title="Processing Requests"
          subtitle="Server-recorded orchestration requests ordered by most recent."
        />
        <CardBody className="space-y-4">
          {items.length === 0 ? (
            <div className="rounded-lg border border-dashed border-line py-10 text-center">
              <ClipboardCheck className="mx-auto h-8 w-8 text-content-secondary opacity-60" />
              <p className="mt-2 text-sm font-medium text-content-primary">
                No processing requests recorded
              </p>
              <p className="mt-1 text-xs text-content-secondary">
                Requests submitted from the Processing Queue will appear here with receipt details.
              </p>
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-line text-sm">
                <thead className="bg-subtle">
                  <tr>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Request
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Submitted
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Completed
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Idempotency Key
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Preview Digest
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Status
                    </th>
                    <th className="px-3 py-2 text-right text-xs font-semibold text-content-secondary">
                      Action
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {items.map((req) => (
                    <tr key={req.id} className="hover:bg-subtle/40">
                      <td className="px-3 py-2.5 font-mono text-xs font-semibold text-primary">
                        <Link
                          to={`/college/results/processing/history/${req.id}`}
                          className="hover:underline"
                        >
                          PR-{req.id}
                        </Link>
                      </td>
                      <td className="px-3 py-2.5 text-content-secondary">
                        {formatUtcTimestamp(req.startedAt)}
                      </td>
                      <td className="px-3 py-2.5 text-content-secondary">
                        {req.completedAt ? formatUtcTimestamp(req.completedAt) : 'In progress'}
                      </td>
                      <td className="px-3 py-2.5 font-mono text-xs text-content-secondary">
                        {req.idempotencyKey}
                      </td>
                      <td className="px-3 py-2.5 font-mono text-xs text-content-secondary">
                        {req.previewDigest.slice(0, 12)}…
                      </td>
                      <td className="px-3 py-2.5">
                        <ResultStatusBadge status={req.status} />
                      </td>
                      <td className="px-3 py-2.5 text-right">
                        <Link
                          to={`/college/results/processing/history/${req.id}`}
                          className="text-xs font-semibold text-primary hover:underline"
                        >
                          View Receipt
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
