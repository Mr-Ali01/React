import React from 'react';
import { Link } from 'react-router-dom';
import {
  Activity,
  AlertTriangle,
  Building2,
  CheckCircle2,
  ClipboardCheck,
  Clock,
  Eye,
  FileText,
  Mail,
  RefreshCw,
  ShieldAlert,
  Users,
} from 'lucide-react';
import {
  Cell,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
} from 'recharts';
import { PageContainer } from '@/components/layout/PageContainer';
import {
  CHART_THEME_TOKENS,
  ChartContainer,
  DashboardCard,
  EmptyState,
  KpiCard,
  StatusBadge,
  UnavailableState,
} from '@/components/dashboard';
import { useSuperAdminDashboardSummary } from '@/hooks/useSuperAdminDashboard';
import { useReviewQueue } from '@/hooks/useCollegeReview';
import { useHealth } from '@/hooks/useHealth';
import { isApiError } from '@/services/api';

function formatDate(iso?: string | null): string {
  if (!iso) return '—';
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? '—' : d.toLocaleDateString();
}

export const SuperAdminDashboardPage: React.FC = () => {
  const {
    data: summary,
    isLoading: summaryLoading,
    isError: summaryError,
    error: summaryErrObj,
    refetch: refetchSummary,
  } = useSuperAdminDashboardSummary();

  const {
    data: reviewQueue,
    isLoading: queueLoading,
    isError: queueError,
  } = useReviewQueue({ page: 0, size: 5, sort: 'submittedForReviewAt,desc' });

  const {
    data: health,
    isLoading: healthLoading,
    isError: healthError,
  } = useHealth();

  const distributionData = summary
    ? [
        {
          name: 'Active',
          value: summary.statusDistribution.active,
          color: 'var(--color-success)',
        },
        {
          name: 'Suspended',
          value: summary.statusDistribution.suspended,
          color: 'var(--color-warning)',
        },
        {
          name: 'Inactive',
          value: summary.statusDistribution.inactive,
          color: 'var(--color-text-secondary)',
        },
      ]
    : [];

  const activeDistributionSlices = distributionData.filter((d) => d.value > 0);

  const pendingApps = reviewQueue?.content ?? [];

  return (
    <PageContainer
      title="Platform Dashboard"
      subtitle="Platform governance, college onboarding, and operational overview"
      maxWidth="7xl"
    >
      <div className="space-y-6">
        {summaryError && (
          <div
            role="alert"
            className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 rounded-card border border-error/40 bg-surface p-4"
          >
            <div className="flex items-center gap-2.5 text-sm text-error">
              <AlertTriangle className="h-5 w-5 shrink-0" />
              <span>
                {isApiError(summaryErrObj)
                  ? summaryErrObj.message
                  : 'Unable to load platform dashboard summary.'}
              </span>
            </div>
            <button
              type="button"
              onClick={() => refetchSummary()}
              className="inline-flex items-center gap-1.5 rounded-lg border border-line bg-subtle px-3 py-1.5 text-xs font-medium text-content-primary hover:bg-line"
            >
              <RefreshCw className="h-3.5 w-3.5" />
              Retry
            </button>
          </div>
        )}

        {/* Widgets 1-4: Primary KPI Row */}
        <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
          <KpiCard
            label="Total Colleges"
            value={summaryError ? null : summary?.totalColleges}
            helperText="Approved non-archived institutions"
            icon={Building2}
            tone="primary"
            isLoading={summaryLoading}
            unavailableText="Unavailable"
          />
          <KpiCard
            label="Active Colleges"
            value={summaryError ? null : summary?.activeColleges}
            helperText="Approved & active tenancy"
            icon={CheckCircle2}
            tone="success"
            isLoading={summaryLoading}
            unavailableText="Unavailable"
          />
          <Link to="/admin/colleges/reviews" className="block focus:outline-none">
            <KpiCard
              label="Pending Approvals"
              value={summaryError ? null : summary?.pendingApprovals}
              helperText="Awaiting Super Admin review"
              icon={ClipboardCheck}
              tone="warning"
              isLoading={summaryLoading}
              unavailableText="Unavailable"
            />
          </Link>
          <Link
            to="/admin/colleges?status=SUSPENDED"
            className="block focus:outline-none"
          >
            <KpiCard
              label="Suspended Colleges"
              value={summaryError ? null : summary?.suspendedColleges}
              helperText="Operational access suspended"
              icon={ShieldAlert}
              tone="error"
              isLoading={summaryLoading}
              unavailableText="Unavailable"
            />
          </Link>
        </div>

        {/* Main Content Grid + Right Operational Panels */}
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          {/* Left / Main 2 Columns */}
          <div className="lg:col-span-2 space-y-6">
            {/* Widgets 5 & 6: Trend + Status Distribution */}
            <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
              <ChartContainer
                title="College Registration Trend"
                subtitle="Historical submission & approval series"
                heightClass="h-56"
              >
                <UnavailableState
                  title="Trend Data Unavailable"
                  description="Time-series registration aggregation is not yet enabled."
                />
              </ChartContainer>

              <ChartContainer
                title="College Status Distribution"
                subtitle="Approved operational college breakdown"
                heightClass="h-auto min-h-[14rem]"
              >
                {summaryLoading ? (
                  <div className="flex h-44 items-center justify-center text-xs text-content-secondary">
                    Loading distribution...
                  </div>
                ) : summaryError || !summary ? (
                  <UnavailableState
                    title="Distribution Unavailable"
                    description="Unable to load status distribution."
                  />
                ) : summary.totalColleges === 0 ? (
                  <EmptyState
                    title="No Approved Colleges"
                    description="Approved colleges will appear here once onboarded."
                  />
                ) : (
                  <div className="flex flex-col sm:flex-row items-center gap-4 py-1">
                    <div className="relative h-36 w-36 shrink-0">
                      <ResponsiveContainer width="100%" height="100%">
                        <PieChart>
                          <Pie
                            data={activeDistributionSlices}
                            dataKey="value"
                            nameKey="name"
                            innerRadius={40}
                            outerRadius={60}
                            paddingAngle={activeDistributionSlices.length > 1 ? 2 : 0}
                          >
                            {activeDistributionSlices.map((entry) => (
                              <Cell key={entry.name} fill={entry.color} />
                            ))}
                          </Pie>
                          <Tooltip contentStyle={CHART_THEME_TOKENS.tooltipStyle} />
                        </PieChart>
                      </ResponsiveContainer>
                      <div className="pointer-events-none absolute inset-0 flex flex-col items-center justify-center">
                        <span className="text-lg font-bold text-content-primary">
                          {summary.totalColleges}
                        </span>
                        <span className="text-[11px] text-content-secondary">
                          Colleges
                        </span>
                      </div>
                    </div>
                    <ul className="w-full min-w-0 flex-1 space-y-2 text-xs">
                      {distributionData.map((item) => (
                        <li
                          key={item.name}
                          className="flex items-center justify-between gap-2"
                        >
                          <span className="flex items-center gap-2 min-w-0 text-content-secondary">
                            <span
                              className="h-2.5 w-2.5 shrink-0 rounded-full"
                              style={{ backgroundColor: item.color }}
                            />
                            <span className="truncate">{item.name}</span>
                          </span>
                          <span className="shrink-0 font-semibold text-content-primary">
                            {item.value}
                          </span>
                        </li>
                      ))}
                    </ul>
                  </div>
                )}
              </ChartContainer>
            </div>

            {/* Widget 7: Recent Pending Applications */}
            <DashboardCard
              title="Recent Pending Applications"
              subtitle="Latest submissions awaiting Super Admin review"
              action={
                <Link
                  to="/admin/colleges/reviews"
                  className="text-xs font-medium text-primary hover:underline"
                >
                  View Queue
                </Link>
              }
            >
              {queueLoading ? (
                <p className="py-6 text-center text-sm text-content-secondary">
                  Loading pending applications...
                </p>
              ) : queueError ? (
                <p className="py-6 text-center text-sm text-error">
                  Unable to load pending applications.
                </p>
              ) : pendingApps.length === 0 ? (
                <EmptyState
                  title="No Pending Applications"
                  description="All submitted college registrations have been reviewed."
                />
              ) : (
                <div className="overflow-x-auto">
                  <table className="min-w-full divide-y divide-line text-sm">
                    <thead>
                      <tr className="text-left text-xs font-semibold uppercase tracking-wider text-content-secondary">
                        <th className="py-2.5 pr-4">College Name</th>
                        <th className="py-2.5 pr-4">Code</th>
                        <th className="py-2.5 pr-4">Submitted Date</th>
                        <th className="py-2.5 pr-4">Status</th>
                        <th className="py-2.5 text-right">Action</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-line">
                      {pendingApps.map((app) => {
                        const targetId = app.collegeId;
                        return (
                          <tr key={targetId ?? app.registrationId}>
                            <td className="py-2.5 pr-4 font-medium text-content-primary">
                              {app.legalName || 'Unnamed College'}
                            </td>
                            <td className="py-2.5 pr-4 font-mono text-xs text-content-secondary">
                              {app.collegeCode || '—'}
                            </td>
                            <td className="py-2.5 pr-4 text-xs text-content-secondary">
                              {formatDate(app.submittedForReviewAt)}
                            </td>
                            <td className="py-2.5 pr-4">
                              <StatusBadge
                                label={app.status}
                                variant="warning"
                              />
                            </td>
                            <td className="py-2.5 text-right">
                              {targetId ? (
                                <Link
                                  to={`/admin/colleges/reviews/${targetId}`}
                                  className="inline-flex items-center gap-1 rounded-lg border border-line bg-subtle px-2.5 py-1 text-xs font-medium text-content-primary hover:bg-line"
                                >
                                  <Eye className="h-3.5 w-3.5" />
                                  Review
                                </Link>
                              ) : (
                                '—'
                              )}
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )}
            </DashboardCard>

            {/* Widget 8: Platform Usage Trend */}
            <ChartContainer
              title="Platform Usage Trend"
              subtitle="Authenticated activity & session trends"
              heightClass="h-44"
            >
              <UnavailableState
                title="Usage Analytics Unavailable"
                description="Login-event aggregation is not yet enabled on the backend."
              />
            </ChartContainer>
          </div>

          {/* Right Operational Column */}
          <div className="space-y-6">
            {/* Widget 9: Platform Summary */}
            <DashboardCard title="Platform Summary">
              <dl className="space-y-3 text-sm">
                <div className="flex items-center justify-between gap-2">
                  <dt className="text-content-secondary">
                    Total Registrations (All)
                    <span className="block text-[11px] text-content-secondary/80">
                      Includes submitted &amp; draft
                    </span>
                  </dt>
                  <dd className="font-semibold text-content-primary">
                    {summary ? summary.totalApplications : '—'}
                  </dd>
                </div>
                <div className="flex items-center justify-between gap-2">
                  <dt className="text-content-secondary">Approved Colleges</dt>
                  <dd className="font-semibold text-content-primary">
                    {summary ? summary.totalColleges : '—'}
                  </dd>
                </div>
                <div className="flex items-center justify-between gap-2">
                  <dt className="text-content-secondary">
                    Active College Admins
                    <span className="block text-[11px] text-content-secondary/80">
                      Approved colleges
                    </span>
                  </dt>
                  <dd className="font-semibold text-content-primary">
                    {summary ? summary.activeAdministrators : '—'}
                  </dd>
                </div>
                <div className="flex items-center justify-between">
                  <dt className="text-content-secondary">
                    Pending Invitations
                  </dt>
                  <dd className="font-semibold text-content-primary">
                    {summary ? summary.pendingAdminInvitations : '—'}
                  </dd>
                </div>
              </dl>
            </DashboardCard>

            {/* Widget 10: Pending Actions */}
            <DashboardCard title="Pending Actions">
              <ul className="space-y-3 text-sm">
                <li className="flex items-center justify-between gap-2">
                  <Link
                    to="/admin/colleges/reviews"
                    className="flex items-center gap-2 text-content-primary hover:text-primary"
                  >
                    <ClipboardCheck className="h-4 w-4 text-warning" />
                    <span>Applications awaiting review</span>
                  </Link>
                  <StatusBadge
                    label={String(summary?.pendingApprovals ?? '—')}
                    variant="warning"
                  />
                </li>
                <li className="flex items-center justify-between gap-2">
                  <Link
                    to="/admin/colleges"
                    className="flex items-center gap-2 text-content-primary hover:text-primary"
                  >
                    <Mail className="h-4 w-4 text-info" />
                    <span>Invitations awaiting acceptance</span>
                  </Link>
                  <StatusBadge
                    label={String(summary?.pendingAdminInvitations ?? '—')}
                    variant="info"
                  />
                </li>
                <li className="flex items-center justify-between gap-2">
                  <span className="flex items-center gap-2 text-content-secondary">
                    <Clock className="h-4 w-4" />
                    <span>Awaiting college corrections</span>
                  </span>
                  <StatusBadge
                    label={String(summary?.actionRequiredApplications ?? '—')}
                    variant="neutral"
                  />
                </li>
              </ul>
            </DashboardCard>

            {/* Widget 12: System Health */}
            <DashboardCard
              title="System Health"
              action={
                <Link
                  to="/health"
                  className="text-xs font-medium text-primary hover:underline"
                >
                  Details
                </Link>
              }
            >
              {healthLoading ? (
                <p className="text-xs text-content-secondary">
                  Checking system health...
                </p>
              ) : healthError || !health ? (
                <StatusBadge label="Health Check Failed" variant="error" />
              ) : (
                <div className="space-y-2.5 text-sm">
                  <div className="flex items-center justify-between">
                    <span className="flex items-center gap-2 text-content-secondary">
                      <Activity className="h-4 w-4" />
                      Application API
                    </span>
                    <StatusBadge
                      label={health.status}
                      variant={health.status === 'UP' ? 'success' : 'error'}
                    />
                  </div>
                  <div className="flex items-center justify-between">
                    <span className="flex items-center gap-2 text-content-secondary">
                      <Users className="h-4 w-4" />
                      Database
                    </span>
                    <StatusBadge
                      label={health.database}
                      variant={
                        health.database === 'CONNECTED' ? 'success' : 'error'
                      }
                    />
                  </div>
                </div>
              )}
            </DashboardCard>

            {/* Widget 13: Quick Actions */}
            <DashboardCard title="Quick Actions">
              <div className="grid grid-cols-1 gap-2">
                <Link
                  to="/admin/colleges/reviews"
                  className="flex items-center justify-between rounded-lg border border-line bg-subtle px-3 py-2 text-xs font-medium text-content-primary hover:bg-line"
                >
                  <span className="flex items-center gap-2">
                    <ClipboardCheck className="h-4 w-4 text-primary" />
                    Review Applications
                  </span>
                </Link>
                <Link
                  to="/admin/colleges"
                  className="flex items-center justify-between rounded-lg border border-line bg-subtle px-3 py-2 text-xs font-medium text-content-primary hover:bg-line"
                >
                  <span className="flex items-center gap-2">
                    <Building2 className="h-4 w-4 text-primary" />
                    Manage Colleges
                  </span>
                </Link>
                <Link
                  to="/health"
                  className="flex items-center justify-between rounded-lg border border-line bg-subtle px-3 py-2 text-xs font-medium text-content-primary hover:bg-line"
                >
                  <span className="flex items-center gap-2">
                    <Activity className="h-4 w-4 text-primary" />
                    Check System Health
                  </span>
                </Link>
                <span
                  aria-disabled="true"
                  className="flex items-center justify-between rounded-lg border border-line bg-subtle/40 px-3 py-2 text-xs text-content-secondary/60 cursor-not-allowed"
                >
                  <span className="flex items-center gap-2">
                    <FileText className="h-4 w-4" />
                    View Audit Logs
                  </span>
                  <span className="text-[10px] uppercase">Soon</span>
                </span>
              </div>
            </DashboardCard>

            {/* Widget 11: Recent Activity */}
            <DashboardCard title="Recent Activity">
              <UnavailableState
                title="Activity Feed Unavailable"
                description="Global audit-log feed is not yet exposed."
              />
            </DashboardCard>
          </div>
        </div>
      </div>
    </PageContainer>
  );
};
