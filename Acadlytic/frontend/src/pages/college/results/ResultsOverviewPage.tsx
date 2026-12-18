import React from 'react';
import { Link } from 'react-router-dom';
import { PageContainer } from '@/components/layout/PageContainer';
import { LoadingSpinner } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import {
  useCoursePolicyAssignments,
  useExamContexts,
  useGovernanceAuditEvents,
  useImportJobs,
  useManualDrafts,
  useResultCandidates,
  useResultPolicies,
  useResultSetupReadiness,
} from '@/hooks/useResults';
import { isResultFeatureDisabledError } from '@/services/resultService';
import { FeatureUnavailableState, ResultStatusBadge } from '@/components/results/ResultStatusBadge';

export const ResultsOverviewPage: React.FC = () => {
  const readiness = useResultSetupReadiness();
  const policies = useResultPolicies();
  const assignments = useCoursePolicyAssignments(0, 10);
  const contexts = useExamContexts();
  const imports = useImportJobs({ page: 0, size: 5 });
  const drafts = useManualDrafts(0, 5);
  const candidates = useResultCandidates({ page: 0, size: 5 });
  const audit = useGovernanceAuditEvents(0, 5);

  const featureDisabled =
    isResultFeatureDisabledError(readiness.error) ||
    isResultFeatureDisabledError(policies.error);

  return (
    <PageContainer
      title="Result Management Overview"
      subtitle="Configure academic result policies, stage bulk imports or manual entries, and review governance activity."
      breadcrumbs={[
        { label: 'Dashboard', href: '/college/dashboard' },
        { label: 'Result Management' },
      ]}
    >
      {readiness.isLoading ? (
        <div className="flex justify-center py-12">
          <LoadingSpinner />
        </div>
      ) : featureDisabled ? (
        <FeatureUnavailableState />
      ) : (
        <div className="space-y-6">
          {/* Readiness & Setup Status */}
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <Card>
              <CardBody className="space-y-1">
                <p className="text-xs font-medium text-content-secondary">Staging Readiness</p>
                <div className="flex items-center justify-between">
                  <span className="text-lg font-bold text-content-primary">
                    {readiness.data?.stagingStatus ?? 'Unavailable'}
                  </span>
                  <ResultStatusBadge
                    status={readiness.data?.stagingAuthorized ? 'CONFIRMED' : 'WARNING'}
                    label={readiness.data?.stagingAuthorized ? 'Authorized' : 'Setup Incomplete'}
                  />
                </div>
                <Link
                  to="/college/results/setup"
                  className="inline-block text-xs font-medium text-primary hover:underline"
                >
                  Open Result System Setup
                </Link>
              </CardBody>
            </Card>

            <Card>
              <CardBody className="space-y-1">
                <p className="text-xs font-medium text-content-secondary">Policies & Assignments</p>
                <p className="text-lg font-bold text-content-primary">
                  {policies.data?.length ?? '—'} Policies ·{' '}
                  {assignments.data?.courses.totalElements ?? '—'} Courses
                </p>
                <p className="text-xs text-content-secondary">
                  Global Default:{' '}
                  {assignments.data?.globalPolicyCode
                    ? `${assignments.data.globalPolicyCode} v${assignments.data.globalPolicyVersionNumber}`
                    : 'Not activated'}
                </p>
                <Link
                  to="/college/results/assignments"
                  className="inline-block text-xs font-medium text-primary hover:underline"
                >
                  Manage Policy Assignments
                </Link>
              </CardBody>
            </Card>

            <Card>
              <CardBody className="space-y-1">
                <p className="text-xs font-medium text-content-secondary">Examination Contexts</p>
                <p className="text-lg font-bold text-content-primary">
                  {contexts.data?.length ?? '—'} Contexts
                </p>
                <Link
                  to="/college/results/contexts"
                  className="inline-block text-xs font-medium text-primary hover:underline"
                >
                  Configure Contexts & Releases
                </Link>
              </CardBody>
            </Card>

            <Card>
              <CardBody className="space-y-1">
                <p className="text-xs font-medium text-content-secondary">Staged Candidates</p>
                <p className="text-lg font-bold text-content-primary">
                  {candidates.data?.totalElements ?? '—'} Candidates
                </p>
                <p className="text-xs text-content-secondary">
                  Imports: {imports.data?.totalElements ?? '—'} · Manual Drafts:{' '}
                  {drafts.data?.totalElements ?? '—'}
                </p>
                <Link
                  to="/college/results/drafts"
                  className="inline-block text-xs font-medium text-primary hover:underline"
                >
                  Review Drafts & Staged Evidence
                </Link>
              </CardBody>
            </Card>
          </div>

          {/* Quick Actions & Recent Activity */}
          <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
            <Card>
              <CardHeader title="Recent Import Jobs & Manual Drafts" />
              <CardBody className="space-y-3">
                <div className="flex flex-wrap gap-2">
                  <Link
                    to="/college/results/imports"
                    className="rounded-lg bg-primary px-3 py-1.5 text-xs font-medium text-white hover:bg-primary/90"
                  >
                    Bulk Result Import
                  </Link>
                  <Link
                    to="/college/results/manual-entry"
                    className="rounded-lg border border-line bg-surface px-3 py-1.5 text-xs font-medium text-content-primary hover:bg-subtle"
                  >
                    New Manual Result Entry
                  </Link>
                </div>

                {imports.data?.content.length ? (
                  <div className="divide-y divide-line rounded-lg border border-line">
                    {imports.data.content.map((job) => (
                      <Link
                        key={job.id}
                        to={`/college/results/imports`}
                        className="flex items-center justify-between px-3 py-2 text-sm hover:bg-subtle/50"
                      >
                        <span className="truncate font-medium text-content-primary">
                          {job.sourceFilename ?? `Import Job #${job.id} (${job.fileFormat})`}
                        </span>
                        <ResultStatusBadge status={job.jobStatus} />
                      </Link>
                    ))}
                  </div>
                ) : (
                  <p className="text-sm text-content-secondary">No bulk import jobs yet.</p>
                )}
              </CardBody>
            </Card>

            <Card>
              <CardHeader title="Recent Governance Activity" />
              <CardBody className="space-y-3">
                {audit.data?.content.length ? (
                  <div className="divide-y divide-line rounded-lg border border-line">
                    {audit.data.content.map((ev) => (
                      <div
                        key={ev.id}
                        className="flex items-center justify-between gap-2 px-3 py-2 text-xs"
                      >
                        <div className="min-w-0">
                          <p className="font-medium text-content-primary truncate">
                            {ev.eventType}
                          </p>
                          <p className="text-content-secondary truncate">
                            {ev.targetType ?? 'System'} {ev.targetId ? `#${ev.targetId}` : ''} ·{' '}
                            {new Date(ev.occurredAt).toLocaleString()}
                          </p>
                        </div>
                        <ResultStatusBadge status={ev.outcome === 'SUCCESS' ? 'CONFIRMED' : 'WARNING'} label={ev.outcome} />
                      </div>
                    ))}
                  </div>
                ) : (
                  <p className="text-sm text-content-secondary">
                    No governance audit events recorded yet.
                  </p>
                )}
                <Link
                  to="/college/results/audit"
                  className="inline-block text-xs font-medium text-primary hover:underline"
                >
                  View Full Governance Audit
                </Link>
              </CardBody>
            </Card>
          </div>
        </div>
      )}
    </PageContainer>
  );
};
