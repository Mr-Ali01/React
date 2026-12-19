import React, { useMemo } from 'react';
import { Link } from 'react-router-dom';
import { Info } from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, LoadingSpinner } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import {
  FeatureUnavailableState,
  ResultStatusBadge,
} from '@/components/results/ResultStatusBadge';
import { useCourses } from '@/hooks/useAcademic';
import { useRecalculationIntents } from '@/hooks/useResultRecalculation';
import { isApiError } from '@/services/api';
import { isResultFeatureDisabledError } from '@/services/resultService';
import { useAuthStore } from '@/stores/authStore';

export const RecalculationIntentsPage: React.FC = () => {
  const isOwner = useAuthStore((s) => s.user?.role === 'COLLEGE_OWNER');
  const intentsQuery = useRecalculationIntents();
  const coursesQuery = useCourses({ size: 100 });

  const courseNameMap = useMemo(() => {
    const map = new Map<number, string>();
    for (const c of coursesQuery.data?.content ?? []) {
      map.set(c.id, c.code ? `${c.code} — ${c.name}` : c.name);
    }
    return map;
  }, [coursesQuery.data?.content]);

  if (intentsQuery.isLoading) {
    return (
      <PageContainer
        title="Recalculation Intents"
        breadcrumbs={[
          { label: 'Historical Recalculation', href: '/college/results/recalculation/intents' },
          { label: 'Recalculation Intents' },
        ]}
      >
        <div className="flex justify-center py-12">
          <LoadingSpinner />
        </div>
      </PageContainer>
    );
  }

  if (isResultFeatureDisabledError(intentsQuery.error)) {
    return (
      <PageContainer
        title="Recalculation Intents"
        breadcrumbs={[
          { label: 'Historical Recalculation', href: '/college/results/recalculation/intents' },
          { label: 'Recalculation Intents' },
        ]}
      >
        <FeatureUnavailableState
          title="Historical Recalculation Not Enabled"
          detail="Phase 09 historical recalculation endpoints (app.results.processing.enabled) are currently disabled."
        />
      </PageContainer>
    );
  }

  if (isApiError(intentsQuery.error) && intentsQuery.error.status === 403) {
    return (
      <PageContainer
        title="Recalculation Intents"
        breadcrumbs={[
          { label: 'Historical Recalculation', href: '/college/results/recalculation/intents' },
          { label: 'Recalculation Intents' },
        ]}
      >
        <Alert variant="error" title="Access Denied">
          <p className="text-sm">
            You are not authorized to view tenant historical recalculation intents.
          </p>
        </Alert>
      </PageContainer>
    );
  }

  if (intentsQuery.isError || !intentsQuery.data) {
    return (
      <PageContainer
        title="Recalculation Intents"
        breadcrumbs={[
          { label: 'Historical Recalculation', href: '/college/results/recalculation/intents' },
          { label: 'Recalculation Intents' },
        ]}
      >
        <Alert variant="error" title="Unable to Load Recalculation Intents">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-sm">
              {intentsQuery.error instanceof Error
                ? intentsQuery.error.message
                : 'Unable to load recalculation intents.'}
            </p>
            <Button variant="secondary" size="sm" onClick={() => intentsQuery.refetch()}>
              Retry
            </Button>
          </div>
        </Alert>
      </PageContainer>
    );
  }

  const intents = intentsQuery.data;

  return (
    <PageContainer
      title="Recalculation Intents"
      subtitle="Historical changes require an Owner impact preview and explicit confirmation."
      breadcrumbs={[
        { label: 'Historical Recalculation', href: '/college/results/recalculation/intents' },
        { label: 'Recalculation Intents' },
      ]}
      actions={
        <div className="flex flex-wrap gap-2">
          <Link to="/college/results/recalculation/history">
            <Button variant="secondary">Recalculation History</Button>
          </Link>
          {isOwner && (
            <Link to="/college/results/recalculation/preview">
              <Button variant="primary">Open Impact Preview</Button>
            </Link>
          )}
        </div>
      }
    >
      {!isOwner && (
        <div className="flex items-center gap-2 rounded-lg border border-sky-500/30 bg-sky-500/10 px-4 py-3 text-xs text-sky-800 dark:text-sky-200">
          <Info className="h-4 w-4 shrink-0" />
          <span>
            Read-only view. Only the College Owner may preview impact or execute historical
            recalculation.
          </span>
        </div>
      )}

      <Card>
        <CardHeader
          title="Policy Amendment & Deferred Recalculation Intents"
          subtitle="Authorized recalculation intents created from policy activation governance."
        />
        <CardBody>
          {intents.length === 0 ? (
            <p className="py-8 text-center text-sm text-content-secondary">
              No recalculation intents recorded for this college.
            </p>
          ) : (
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-line text-sm">
                <thead className="bg-subtle">
                  <tr>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Intent ID
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Course / Authority Scope
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Prior Policy
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Target Policy
                    </th>
                    <th className="px-3 py-2 text-left text-xs font-semibold text-content-secondary">
                      Activation Ref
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
                  {intents.map((intent) => {
                    const eligibleForPreview = intent.state === 'DEFERRED';
                    return (
                      <tr key={intent.id} className="hover:bg-subtle/40">
                        <td className="px-3 py-2.5 font-mono text-xs font-semibold text-content-primary">
                          INT-{intent.id}
                        </td>
                        <td className="px-3 py-2.5 text-content-secondary">
                          <p className="font-medium text-content-primary">
                            {courseNameMap.get(intent.courseId) ?? `Course #${intent.courseId}`}
                          </p>
                          <p className="text-xs">
                            Scope:{' '}
                            {intent.authorityScopeId
                              ? `#${intent.authorityScopeId}`
                              : 'All Scopes'}
                          </p>
                        </td>
                        <td className="px-3 py-2.5 font-mono text-xs">
                          Policy v{intent.priorPolicyVersionId}
                        </td>
                        <td className="px-3 py-2.5 font-mono text-xs">
                          Policy v{intent.nextPolicyVersionId}
                        </td>
                        <td className="px-3 py-2.5 font-mono text-xs text-content-secondary">
                          Act #{intent.activationId}
                        </td>
                        <td className="px-3 py-2.5">
                          <ResultStatusBadge status={intent.state} />
                        </td>
                        <td className="px-3 py-2.5 text-right">
                          {isOwner && eligibleForPreview ? (
                            <Link
                              to={`/college/results/recalculation/preview?intentId=${intent.id}`}
                            >
                              <Button variant="primary" size="sm">
                                Preview Impact
                              </Button>
                            </Link>
                          ) : (
                            <Link
                              to="/college/results/recalculation/history"
                              className="text-xs font-semibold text-primary hover:underline"
                            >
                              View History
                            </Link>
                          )}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
        </CardBody>
      </Card>
    </PageContainer>
  );
};
