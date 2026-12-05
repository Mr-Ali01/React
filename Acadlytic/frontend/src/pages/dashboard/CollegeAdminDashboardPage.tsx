import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Award,
  BarChart3,
  BookOpen,
  Building2,
  ClipboardCheck,
  FileSpreadsheet,
  FileText,
  GraduationCap,
  Layers,
  ListChecks,
  UserPlus,
  Users,
} from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import {
  ChartContainer,
  DashboardCard,
  KpiCard,
  StatusBadge,
  UnavailableState,
  resolveStatusBadgeVariant,
} from '@/components/dashboard';
import { ApprovedDossierModal } from '@/components/activation';
import { useAuthStore } from '@/stores/authStore';
import { useOwnCollegeProfile } from '@/hooks/useCollegeProfile';
import { useAcademicSummary } from '@/hooks/useAcademic';
import { useMyApplication } from '@/hooks/useOnboarding';

export const CollegeAdminDashboardPage: React.FC = () => {
  const { user } = useAuthStore();
  const { data: profile, isLoading: profileLoading } = useOwnCollegeProfile();
  const { data: academicSummary } = useAcademicSummary();
  const { data: application, isLoading: appLoading } = useMyApplication();
  const [isDossierOpen, setIsDossierOpen] = useState(false);

  const collegeName =
    profile?.name ||
    user?.collegeName ||
    application?.college?.name ||
    'Affiliated College';
  const collegeCode =
    profile?.code || user?.collegeCode || application?.college?.code || '—';
  const universityName =
    profile?.affiliatedUniversityName ||
    application?.currentRevision?.profile?.affiliatedUniversityName ||
    'University affiliation not specified';
  const collegeStatus =
    profile?.status || user?.collegeStatus || application?.college?.status || 'ACTIVE';

  return (
    <PageContainer
      title="College Dashboard"
      subtitle="Academic operations, enrollment overview, and institutional governance"
      maxWidth="7xl"
    >
      <div className="space-y-6">
        {/* Widget 1: Compact College Identity Banner */}
        <section className="rounded-card border border-line border-l-4 border-l-primary bg-gradient-to-r from-nav-active/50 via-surface to-surface p-5 shadow-sm">
          <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
            <div className="flex items-start gap-4 min-w-0">
              <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-xl bg-nav-active text-nav-active-text ring-1 ring-primary/20">
                <Building2 className="h-6 w-6" />
              </div>
              <div className="min-w-0">
                <div className="flex flex-wrap items-center gap-2">
                  <h2 className="text-lg font-bold text-content-primary break-words">
                    {profileLoading ? 'Loading institution...' : collegeName}
                  </h2>
                  <StatusBadge
                    label={collegeStatus}
                    variant={resolveStatusBadgeVariant(collegeStatus)}
                  />
                </div>
                <div className="mt-1 flex flex-wrap items-center gap-x-4 gap-y-1 text-xs text-content-secondary">
                  <span className="flex items-center gap-1">
                    <GraduationCap className="h-3.5 w-3.5" />
                    {universityName}
                  </span>
                  <span className="font-mono">Code: {collegeCode}</span>
                  {profile?.hasLogo && (
                    <span className="inline-flex items-center rounded-full border border-line bg-subtle px-2 py-0.5 text-[11px] font-medium text-content-secondary">
                      Logo on file
                    </span>
                  )}
                </div>
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-2 shrink-0">
              <Link
                to="/college/profile"
                className="inline-flex items-center gap-1.5 rounded-lg border border-line bg-subtle px-3 py-1.5 text-xs font-medium text-content-primary hover:bg-line"
              >
                <Building2 className="h-3.5 w-3.5" />
                College Profile
              </Link>
              <button
                type="button"
                onClick={() => setIsDossierOpen(true)}
                className="inline-flex items-center gap-1.5 rounded-lg border border-line bg-surface px-3 py-1.5 text-xs font-medium text-content-secondary hover:bg-subtle hover:text-content-primary"
              >
                <FileText className="h-3.5 w-3.5" />
                Approved Dossier
              </button>
            </div>
          </div>
        </section>

        {/* Widgets 2-5: Primary KPI Row */}
        <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
          <KpiCard
            label="Total Students"
            value={null}
            helperText="Enrolled student roster"
            icon={Users}
            tone="primary"
            unavailableText="Not yet available"
          />
          <KpiCard
            label="Active Courses"
            value={academicSummary ? String(academicSummary.activeCoursesCount) : null}
            helperText="Academic degree courses"
            icon={Layers}
            tone="info"
            unavailableText="Loading..."
          />
          <KpiCard
            label="Overall Pass Rate"
            value={null}
            helperText="Authoritative processed outcomes"
            icon={BarChart3}
            tone="success"
            unavailableText="Not yet available"
          />
          <KpiCard
            label="Open Backlogs"
            value={null}
            helperText="Unresolved subject requirements"
            icon={BookOpen}
            tone="warning"
            unavailableText="Not yet available"
          />
        </div>

        {/* Main Academic Grid + Right Operational Panels */}
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <div className="lg:col-span-2 space-y-6">
            {/* Widgets 6 & 7: Semester Performance Trend + Backlog Distribution */}
            <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
              <ChartContainer
                title="Semester Performance Trend"
                subtitle="Authoritative processed academic outcomes"
                heightClass="h-auto"
              >
                <UnavailableState
                  title="Performance Trend Unavailable"
                  description="Available once academic analytics are enabled."
                />
              </ChartContainer>

              <ChartContainer
                title="Backlog Distribution"
                subtitle="Affected students by unresolved backlog count"
                heightClass="h-auto"
              >
                <UnavailableState
                  title="Backlog Distribution Unavailable"
                  description="Available once backlog tracking is enabled."
                />
              </ChartContainer>
            </div>

            {/* Widget 8: Student Enrollment Trend */}
            <ChartContainer
              title="Student Enrollment Trend"
              subtitle="Authoritative student enrollment records"
              heightClass="h-auto"
            >
              <UnavailableState
                title="Enrollment Trend Unavailable"
                description="Available once student enrollment records are enabled."
              />
            </ChartContainer>

            {/* Widget 9: Recent Result Imports */}
            <DashboardCard
              title="Recent Result Imports"
              subtitle="Latest examination result ingestion batches"
            >
              <div className="overflow-x-auto pb-3">
                <table className="min-w-full divide-y divide-line text-xs">
                  <thead>
                    <tr className="text-left font-semibold uppercase tracking-wider text-content-secondary">
                      <th className="py-2 pr-3">File Name</th>
                      <th className="py-2 pr-3">Program</th>
                      <th className="py-2 pr-3">Semester</th>
                      <th className="py-2 pr-3">Uploaded Date</th>
                      <th className="py-2 pr-3">Status</th>
                      <th className="py-2 text-right">Action</th>
                    </tr>
                  </thead>
                </table>
              </div>
              <UnavailableState
                title="Result Imports Unavailable"
                description="Result import, validation, and processing workflows will appear here once enabled."
              />
            </DashboardCard>
          </div>

          {/* Right Operational Column */}
          <div className="space-y-6">
            {/* Widget 10: Institution Summary */}
            <DashboardCard title="Institution Summary">
              <dl className="space-y-3 text-sm">
                <div className="flex items-center justify-between">
                  <dt className="text-content-secondary">Active Students</dt>
                  <dd className="text-xs font-medium text-content-secondary">
                    Not yet available
                  </dd>
                </div>
                <div className="flex items-center justify-between">
                  <dt className="text-content-secondary">Active Programs</dt>
                  <dd className="text-xs font-medium text-content-secondary">
                    Not yet available
                  </dd>
                </div>
                <div className="flex items-center justify-between">
                  <dt className="text-content-secondary">Processed Results</dt>
                  <dd className="text-xs font-medium text-content-secondary">
                    Not yet available
                  </dd>
                </div>
                <div className="flex items-center justify-between">
                  <dt className="text-content-secondary">
                    Students with Backlogs
                  </dt>
                  <dd className="text-xs font-medium text-content-secondary">
                    Not yet available
                  </dd>
                </div>
                <div className="flex items-center justify-between">
                  <dt className="text-content-secondary">
                    Last Result Processed
                  </dt>
                  <dd className="text-xs font-medium text-content-secondary">
                    Not yet available
                  </dd>
                </div>
              </dl>
            </DashboardCard>

            {/* Widget 11: Academic Tasks */}
            <DashboardCard title="Academic Tasks">
              <ul className="space-y-2.5 text-xs text-content-secondary">
                <li className="flex items-center justify-between gap-2">
                  <span className="flex items-center gap-2">
                    <FileSpreadsheet className="h-4 w-4 shrink-0" />
                    Imports awaiting validation
                  </span>
                  <StatusBadge label="Coming Soon" variant="neutral" className="shrink-0" />
                </li>
                <li className="flex items-center justify-between gap-2">
                  <span className="flex items-center gap-2">
                    <ListChecks className="h-4 w-4 shrink-0" />
                    Validation issues requiring resolution
                  </span>
                  <StatusBadge label="Coming Soon" variant="neutral" className="shrink-0" />
                </li>
                <li className="flex items-center justify-between gap-2">
                  <span className="flex items-center gap-2">
                    <ClipboardCheck className="h-4 w-4 shrink-0" />
                    Validated batches awaiting processing
                  </span>
                  <StatusBadge label="Coming Soon" variant="neutral" className="shrink-0" />
                </li>
              </ul>
            </DashboardCard>

            {/* Widget 13: Quick Actions */}
            <DashboardCard title="Quick Actions">
              <div className="grid grid-cols-1 gap-2">
                <Link
                  to="/college/profile"
                  className="flex items-center justify-between rounded-lg border border-line bg-subtle px-3 py-2 text-xs font-medium text-content-primary hover:bg-line"
                >
                  <span className="flex items-center gap-2">
                    <Building2 className="h-4 w-4 text-primary" />
                    Manage College Profile
                  </span>
                </Link>
                <Link
                  to="/college/academic/courses"
                  className="flex items-center justify-between rounded-lg border border-line bg-subtle px-3 py-2 text-xs font-medium text-content-primary hover:bg-line"
                >
                  <span className="flex items-center gap-2">
                    <Layers className="h-4 w-4 text-primary" />
                    Manage Courses
                  </span>
                </Link>
                {[
                  { label: 'Add Student', Icon: UserPlus },
                  { label: 'Import Results', Icon: FileSpreadsheet },
                  { label: 'View Backlogs', Icon: BookOpen },
                  { label: 'Academic Passport', Icon: Award },
                  { label: 'View Analytics', Icon: BarChart3 },
                ].map(({ label, Icon }) => (
                  <span
                    key={label}
                    aria-disabled="true"
                    className="flex items-center justify-between rounded-lg border border-line bg-subtle/40 px-3 py-2 text-xs text-content-secondary/60 cursor-not-allowed"
                  >
                    <span className="flex items-center gap-2">
                      <Icon className="h-4 w-4" />
                      {label}
                    </span>
                    <span className="shrink-0 rounded bg-subtle px-1.5 py-0.5 text-[9px] font-semibold uppercase tracking-wide">
                      Soon
                    </span>
                  </span>
                ))}
              </div>
            </DashboardCard>

            {/* Widget 12: Recent Activity */}
            <DashboardCard title="Recent Activity">
              <UnavailableState
                title="Activity Feed Unavailable"
                description="Institutional academic events will appear here as modules go live."
              />
            </DashboardCard>
          </div>
        </div>

        {/* Preserved Read-Only Approved Registration Dossier Modal */}
        <ApprovedDossierModal
          isOpen={isDossierOpen}
          onClose={() => setIsDossierOpen(false)}
          application={application ?? null}
          isLoading={appLoading}
        />
      </div>
    </PageContainer>
  );
};
