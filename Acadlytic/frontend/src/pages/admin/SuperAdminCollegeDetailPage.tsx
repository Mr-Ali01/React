import React, { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  Award,
  Building2,
  Calendar,
  CheckCircle2,
  ChevronRight,
  Clock,
  Globe,
  Home,
  Info,
  Lock,
  Mail,
  MapPin,
  Phone,
  ShieldCheck,
  User,
  Users,
} from 'lucide-react';
import { clsx } from 'clsx';
import { PageContainer } from '@/components/layout/PageContainer';
import { Button, ErrorState, LoadingSpinner } from '@/components/ui';
import {
  CollegeStatusTransitionModal,
  getAllowedTargetStatuses,
} from '@/components/colleges';
import { CollegeUniversityReconciliationCard } from '@/components/central-academic/CollegeUniversityReconciliationCard';
import { useCollegeDetail } from '@/hooks/useCollegeManagement';

const OPERATIONAL_STATUS_LABELS: Record<string, string> = {
  ACTIVE: 'Active',
  SUSPENDED: 'Suspended',
  INACTIVE: 'Inactive',
  PENDING_VERIFICATION: 'Pending Verification',
};

const APPROVAL_STATUS_LABELS: Record<string, string> = {
  APPROVED: 'Approved',
  PENDING: 'Pending',
  ACTION_REQUIRED: 'Action Required',
  REJECTED: 'Rejected',
};

const USER_STATUS_LABELS: Record<string, string> = {
  ACTIVE: 'Active',
  SUSPENDED: 'Suspended',
  INACTIVE: 'Inactive',
};

const statusBadgeClass = (status: string) => {
  switch (status) {
    case 'ACTIVE':
    case 'APPROVED':
      return 'bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800/70';
    case 'SUSPENDED':
    case 'ACTION_REQUIRED':
      return 'bg-amber-50 text-amber-800 border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800/70';
    case 'INACTIVE':
    case 'REJECTED':
      return 'bg-rose-50 text-rose-700 border-rose-200 dark:bg-rose-950/50 dark:text-rose-300 dark:border-rose-800/70';
    case 'PENDING_VERIFICATION':
    case 'PENDING':
      return 'bg-blue-50 text-blue-700 border-blue-200 dark:bg-blue-950/50 dark:text-blue-300 dark:border-blue-800/70';
    default:
      return 'bg-subtle text-content-secondary border-line';
  }
};

const renderValueOrFallback = (value?: string | number | null) => {
  if (value === null || value === undefined || String(value).trim() === '') {
    return (
      <span className="text-content-secondary italic font-normal">
        Not provided
      </span>
    );
  }
  return <span className="font-medium text-content-primary break-words">{value}</span>;
};

export const SuperAdminCollegeDetailPage: React.FC = () => {
  const { collegeId } = useParams<{ collegeId: string }>();
  const numericId = Number(collegeId);
  const isValidId = Number.isInteger(numericId) && numericId > 0;

  const { data: college, isLoading, isError, refetch } = useCollegeDetail(
    numericId,
    isValidId
  );

  const [isStatusOpen, setIsStatusOpen] = useState(false);

  if (!isValidId) {
    return (
      <PageContainer maxWidth="7xl">
        <ErrorState
          title="Invalid College ID"
          message="The requested college identifier is invalid."
        />
      </PageContainer>
    );
  }

  if (isLoading) {
    return (
      <PageContainer maxWidth="7xl">
        <div className="py-16 flex flex-col items-center justify-center rounded-2xl border border-line bg-surface shadow-sm">
          <LoadingSpinner size="lg" />
          <p className="mt-3 text-sm text-content-secondary font-medium">
            Loading college details...
          </p>
        </div>
      </PageContainer>
    );
  }

  if (isError || !college) {
    return (
      <PageContainer maxWidth="7xl">
        <ErrorState
          title="Failed to load college details"
          message="The college could not be retrieved."
          onRetry={() => refetch()}
        />
      </PageContainer>
    );
  }

  const canManageStatus =
    !college.permanentlyRejected &&
    !college.archivedAt &&
    college.approvalStatus === 'APPROVED' &&
    getAllowedTargetStatuses(college.status).length > 0;

  const cityState = [college.city, college.state].filter(Boolean).join(', ');
  const countryPostal = [college.country, college.postalCode]
    .filter(Boolean)
    .join(' ');

  const safeWebsiteUrl =
    college.websiteUrl &&
    /^https?:\/\//i.test(college.websiteUrl.trim())
      ? college.websiteUrl.trim()
      : null;

  return (
    <PageContainer maxWidth="7xl">
      <div className="space-y-6">
        {/* Breadcrumb & Back Navigation */}
        <div className="space-y-3">
          <nav
            aria-label="Breadcrumb"
            className="flex flex-wrap items-center gap-1.5 text-xs text-content-secondary"
          >
            <Link
              to="/admin/dashboard"
              className="inline-flex items-center gap-1 hover:text-content-primary transition-colors"
            >
              <Home className="h-3.5 w-3.5" />
              <span>College Management</span>
            </Link>
            <ChevronRight className="h-3.5 w-3.5" />
            <Link
              to="/admin/colleges"
              className="hover:text-content-primary transition-colors"
            >
              College Directory
            </Link>
            <ChevronRight className="h-3.5 w-3.5" />
            <span className="font-semibold text-primary">College Details</span>
          </nav>

          <div>
            <Link
              to="/admin/colleges"
              className="inline-flex items-center gap-1.5 rounded-lg border border-line bg-surface px-3 py-1.5 text-xs font-medium text-content-primary shadow-xs hover:bg-subtle transition-colors"
            >
              <ArrowLeft className="h-3.5 w-3.5" />
              <span>Back to College Directory</span>
            </Link>
          </div>
        </div>

        {/* College Identity & Governance Banner */}
        <div className="rounded-2xl border border-line bg-surface p-5 sm:p-6 shadow-sm">
          <div className="flex flex-col lg:flex-row lg:items-center lg:justify-between gap-4">
            <div className="flex items-start sm:items-center gap-3.5 min-w-0">
              <div className="h-12 w-12 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
                <Building2 className="h-6 w-6" />
              </div>
              <div className="min-w-0 space-y-1">
                <h1 className="text-lg sm:text-xl font-bold tracking-tight text-content-primary break-words">
                  {college.name}
                </h1>
                <div className="flex flex-wrap items-center gap-2">
                  <span className="inline-flex items-center rounded-md bg-subtle border border-line px-2 py-0.5 text-xs font-mono text-content-secondary">
                    {college.code}
                  </span>
                </div>
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-2.5 lg:justify-end">
              <span
                title="Operational Status"
                className={clsx(
                  'inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-semibold border whitespace-nowrap',
                  statusBadgeClass(college.status)
                )}
              >
                <CheckCircle2 className="h-3.5 w-3.5" />
                <span>
                  {OPERATIONAL_STATUS_LABELS[college.status] ||
                    college.status.replace(/_/g, ' ')}
                </span>
              </span>

              <span
                title="Approval Status"
                className={clsx(
                  'inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-semibold border whitespace-nowrap',
                  statusBadgeClass(college.approvalStatus)
                )}
              >
                <CheckCircle2 className="h-3.5 w-3.5" />
                <span>
                  {APPROVAL_STATUS_LABELS[college.approvalStatus] ||
                    college.approvalStatus.replace(/_/g, ' ')}
                </span>
              </span>

              <span className="text-xs font-medium text-content-secondary px-1.5 whitespace-nowrap">
                Version: v{college.version}
              </span>

              <div className="hidden sm:block h-6 w-px bg-line" />

              <Button
                variant="outline"
                size="sm"
                onClick={() => setIsStatusOpen(true)}
                disabled={!canManageStatus}
                className="whitespace-nowrap"
              >
                <ShieldCheck className="h-4 w-4 mr-1.5 text-primary" />
                Change Status
              </Button>
            </div>
          </div>
        </div>

        {/* Main Two-Column Content */}
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
          {/* Left Column: Institutional Profile (Read-Only) */}
          <div className="lg:col-span-7 rounded-2xl border border-line bg-surface p-5 sm:p-6 shadow-sm space-y-5">
            <div className="space-y-1">
              <div className="flex flex-wrap items-center gap-2.5">
                <h2 className="text-base sm:text-lg font-bold text-content-primary tracking-tight">
                  Institutional Profile
                </h2>
                <span className="inline-flex items-center gap-1 rounded-full border border-line bg-subtle px-2.5 py-0.5 text-[11px] font-medium text-content-secondary">
                  <Lock className="h-3 w-3" />
                  <span>Read-Only</span>
                </span>
              </div>
              <p className="text-xs sm:text-sm text-content-secondary">
                Institutional and operational information for this college.
              </p>
            </div>

            {/* A. Institutional Information */}
            <div className="rounded-xl border border-line overflow-hidden">
              <div className="px-4 py-2.5 bg-subtle/70 border-b border-line flex items-center gap-2">
                <Building2 className="h-4 w-4 text-primary shrink-0" />
                <h3 className="text-xs sm:text-sm font-semibold text-content-primary">
                  Institutional Information
                </h3>
              </div>
              <dl className="divide-y divide-line text-xs sm:text-sm">
                <div className="px-4 py-3 grid grid-cols-1 sm:grid-cols-12 gap-1 sm:gap-4 items-center">
                  <dt className="sm:col-span-5 flex items-center gap-2 text-content-secondary">
                    <Building2 className="h-3.5 w-3.5 shrink-0" />
                    <span>Affiliated University</span>
                  </dt>
                  <dd className="sm:col-span-7">
                    {renderValueOrFallback(college.affiliatedUniversityName)}
                  </dd>
                </div>
                <div className="px-4 py-3 grid grid-cols-1 sm:grid-cols-12 gap-1 sm:gap-4 items-center">
                  <dt className="sm:col-span-5 flex items-center gap-2 text-content-secondary">
                    <Award className="h-3.5 w-3.5 shrink-0" />
                    <span>Accreditation</span>
                  </dt>
                  <dd className="sm:col-span-7">
                    {renderValueOrFallback(college.accreditationDetails)}
                  </dd>
                </div>
                <div className="px-4 py-3 grid grid-cols-1 sm:grid-cols-12 gap-1 sm:gap-4 items-center">
                  <dt className="sm:col-span-5 flex items-center gap-2 text-content-secondary">
                    <Calendar className="h-3.5 w-3.5 shrink-0" />
                    <span>Established Year</span>
                  </dt>
                  <dd className="sm:col-span-7">
                    {renderValueOrFallback(college.establishedYear)}
                  </dd>
                </div>
              </dl>
            </div>

            {/* B. Address */}
            <div className="rounded-xl border border-line overflow-hidden">
              <div className="px-4 py-2.5 bg-subtle/70 border-b border-line flex items-center gap-2">
                <MapPin className="h-4 w-4 text-primary shrink-0" />
                <h3 className="text-xs sm:text-sm font-semibold text-content-primary">
                  Address
                </h3>
              </div>
              <dl className="divide-y divide-line text-xs sm:text-sm">
                <div className="px-4 py-3 grid grid-cols-1 sm:grid-cols-12 gap-1 sm:gap-4 items-center">
                  <dt className="sm:col-span-5 flex items-center gap-2 text-content-secondary">
                    <Building2 className="h-3.5 w-3.5 shrink-0" />
                    <span>Address Line 1</span>
                  </dt>
                  <dd className="sm:col-span-7">
                    {renderValueOrFallback(college.addressLine1)}
                  </dd>
                </div>
                <div className="px-4 py-3 grid grid-cols-1 sm:grid-cols-12 gap-1 sm:gap-4 items-center">
                  <dt className="sm:col-span-5 flex items-center gap-2 text-content-secondary">
                    <Building2 className="h-3.5 w-3.5 shrink-0" />
                    <span>Address Line 2</span>
                  </dt>
                  <dd className="sm:col-span-7">
                    {renderValueOrFallback(college.addressLine2)}
                  </dd>
                </div>
                <div className="px-4 py-3 grid grid-cols-1 sm:grid-cols-12 gap-1 sm:gap-4 items-center">
                  <dt className="sm:col-span-5 flex items-center gap-2 text-content-secondary">
                    <MapPin className="h-3.5 w-3.5 shrink-0" />
                    <span>City / State</span>
                  </dt>
                  <dd className="sm:col-span-7">
                    {renderValueOrFallback(cityState)}
                  </dd>
                </div>
                <div className="px-4 py-3 grid grid-cols-1 sm:grid-cols-12 gap-1 sm:gap-4 items-center">
                  <dt className="sm:col-span-5 flex items-center gap-2 text-content-secondary">
                    <Globe className="h-3.5 w-3.5 shrink-0" />
                    <span>Country / Postal Code</span>
                  </dt>
                  <dd className="sm:col-span-7">
                    {renderValueOrFallback(countryPostal)}
                  </dd>
                </div>
              </dl>
            </div>

            {/* C. Contact Information */}
            <div className="rounded-xl border border-line overflow-hidden">
              <div className="px-4 py-2.5 bg-subtle/70 border-b border-line flex items-center gap-2">
                <Phone className="h-4 w-4 text-primary shrink-0" />
                <h3 className="text-xs sm:text-sm font-semibold text-content-primary">
                  Contact Information
                </h3>
              </div>
              <dl className="divide-y divide-line text-xs sm:text-sm">
                <div className="px-4 py-3 grid grid-cols-1 sm:grid-cols-12 gap-1 sm:gap-4 items-center">
                  <dt className="sm:col-span-5 flex items-center gap-2 text-content-secondary">
                    <Phone className="h-3.5 w-3.5 shrink-0" />
                    <span>Contact Phone</span>
                  </dt>
                  <dd className="sm:col-span-7">
                    {renderValueOrFallback(college.contactPhone)}
                  </dd>
                </div>
                <div className="px-4 py-3 grid grid-cols-1 sm:grid-cols-12 gap-1 sm:gap-4 items-center">
                  <dt className="sm:col-span-5 flex items-center gap-2 text-content-secondary">
                    <Mail className="h-3.5 w-3.5 shrink-0" />
                    <span>Contact Email</span>
                  </dt>
                  <dd className="sm:col-span-7 break-all">
                    {renderValueOrFallback(college.contactEmail)}
                  </dd>
                </div>
                <div className="px-4 py-3 grid grid-cols-1 sm:grid-cols-12 gap-1 sm:gap-4 items-center">
                  <dt className="sm:col-span-5 flex items-center gap-2 text-content-secondary">
                    <Globe className="h-3.5 w-3.5 shrink-0" />
                    <span>Website</span>
                  </dt>
                  <dd className="sm:col-span-7 break-all">
                    {safeWebsiteUrl ? (
                      <a
                        href={safeWebsiteUrl}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="font-medium text-primary hover:underline"
                      >
                        {safeWebsiteUrl}
                      </a>
                    ) : (
                      renderValueOrFallback(college.websiteUrl)
                    )}
                  </dd>
                </div>
              </dl>
            </div>
          </div>

          {/* Right Column: Institutional Ownership & Administration */}
          <div className="lg:col-span-5 rounded-2xl border border-line bg-surface p-5 sm:p-6 shadow-sm space-y-5">
            <div className="space-y-1">
              <h2 className="text-base sm:text-lg font-bold text-content-primary tracking-tight">
                Institutional Ownership &amp; Administration
              </h2>
              <p className="text-xs sm:text-sm text-content-secondary">
                Ownership and administrative access for this institution.
              </p>
            </div>

            {/* A. College Owner */}
            <div className="rounded-xl border border-line overflow-hidden">
              <div className="px-4 py-2.5 bg-subtle/70 border-b border-line flex items-center gap-2">
                <Users className="h-4 w-4 text-primary shrink-0" />
                <h3 className="text-xs sm:text-sm font-semibold text-content-primary">
                  College Owner
                </h3>
              </div>
              <div className="p-4">
                {college.collegeOwner ? (
                  <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                    <div className="flex items-start sm:items-center gap-3 min-w-0">
                      <div className="h-10 w-10 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
                        <User className="h-5 w-5" />
                      </div>
                      <div className="min-w-0">
                        <div className="text-sm font-semibold text-content-primary break-words">
                          {college.collegeOwner.fullName}
                        </div>
                        <div className="text-xs text-content-secondary break-all">
                          {college.collegeOwner.email}
                        </div>
                      </div>
                    </div>
                    <div className="flex flex-wrap items-center gap-1.5 shrink-0">
                      <span
                        className={clsx(
                          'inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-semibold border whitespace-nowrap',
                          statusBadgeClass(college.collegeOwner.status)
                        )}
                      >
                        <CheckCircle2 className="h-3 w-3" />
                        <span>
                          {USER_STATUS_LABELS[college.collegeOwner.status] ||
                            college.collegeOwner.status}
                        </span>
                      </span>
                      <span
                        className={clsx(
                          'inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-semibold border whitespace-nowrap',
                          college.collegeOwner.emailVerified
                            ? 'bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800/70'
                            : 'bg-amber-50 text-amber-800 border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800/70'
                        )}
                      >
                        <CheckCircle2 className="h-3 w-3" />
                        <span>
                          {college.collegeOwner.emailVerified
                            ? 'Verified'
                            : 'Unverified'}
                        </span>
                      </span>
                    </div>
                  </div>
                ) : (
                  <p className="text-xs sm:text-sm text-content-secondary italic">
                    No College Owner record found.
                  </p>
                )}
              </div>
            </div>

            {/* B. Delegated Administrator */}
            <div className="rounded-xl border border-line overflow-hidden">
              <div className="px-4 py-2.5 bg-subtle/70 border-b border-line flex items-center gap-2">
                <Users className="h-4 w-4 text-primary shrink-0" />
                <h3 className="text-xs sm:text-sm font-semibold text-content-primary">
                  Delegated Administrator
                </h3>
              </div>
              <div className="p-4">
                {college.activeAdmin ? (
                  <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                    <div className="flex items-start sm:items-center gap-3 min-w-0">
                      <div className="h-10 w-10 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
                        <User className="h-5 w-5" />
                      </div>
                      <div className="min-w-0">
                        <div className="text-sm font-semibold text-content-primary break-words">
                          {college.activeAdmin.fullName}
                        </div>
                        <div className="text-xs text-content-secondary break-all">
                          {college.activeAdmin.email}
                        </div>
                      </div>
                    </div>
                    <div className="flex flex-wrap items-center gap-1.5 shrink-0">
                      <span
                        className={clsx(
                          'inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-semibold border whitespace-nowrap',
                          statusBadgeClass(college.activeAdmin.status)
                        )}
                      >
                        <CheckCircle2 className="h-3 w-3" />
                        <span>
                          {USER_STATUS_LABELS[college.activeAdmin.status] ||
                            college.activeAdmin.status}
                        </span>
                      </span>
                      <span
                        className={clsx(
                          'inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-semibold border whitespace-nowrap',
                          college.activeAdmin.emailVerified
                            ? 'bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800/70'
                            : 'bg-amber-50 text-amber-800 border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800/70'
                        )}
                      >
                        <CheckCircle2 className="h-3 w-3" />
                        <span>
                          {college.activeAdmin.emailVerified
                            ? 'Verified'
                            : 'Unverified'}
                        </span>
                      </span>
                    </div>
                  </div>
                ) : (
                  <div className="py-5 px-3 text-center space-y-2.5">
                    <div className="inline-flex h-12 w-12 items-center justify-center rounded-full bg-subtle text-content-secondary">
                      <Users className="h-6 w-6" />
                    </div>
                    <div className="space-y-1">
                      <p className="text-sm font-semibold text-content-primary">
                        No delegated administrator assigned
                      </p>
                      <p className="text-xs text-content-secondary max-w-xs mx-auto leading-relaxed">
                        This college currently does not have a delegated College
                        Administrator.
                      </p>
                    </div>
                  </div>
                )}
              </div>
            </div>

            {/* C. Pending Administrator Invitation (Read-Only, only when present) */}
            {college.pendingInvitation && (
              <div className="rounded-xl border border-amber-200 dark:border-amber-800/60 bg-amber-50/60 dark:bg-amber-950/30 p-4 space-y-2">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex items-center gap-2 text-xs font-semibold text-amber-900 dark:text-amber-200">
                    <Clock className="h-4 w-4 text-amber-600 dark:text-amber-400 shrink-0" />
                    <span>Pending Administrator Invitation</span>
                  </div>
                  <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-semibold bg-amber-100 text-amber-800 border border-amber-200 dark:bg-amber-900/50 dark:text-amber-200 dark:border-amber-700/60">
                    Invitation Pending
                  </span>
                </div>
                <div className="text-xs space-y-0.5 text-content-primary">
                  {(college.pendingInvitation.firstName ||
                    college.pendingInvitation.lastName) && (
                    <div className="font-semibold">
                      {[
                        college.pendingInvitation.firstName,
                        college.pendingInvitation.lastName,
                      ]
                        .filter(Boolean)
                        .join(' ')}
                    </div>
                  )}
                  <div className="text-content-secondary break-all">
                    {college.pendingInvitation.email}
                  </div>
                  {college.pendingInvitation.invitationExpiresAt && (
                    <div className="text-[11px] text-content-secondary pt-0.5">
                      Expires:{' '}
                      {new Date(
                        college.pendingInvitation.invitationExpiresAt
                      ).toLocaleString()}
                    </div>
                  )}
                </div>
              </div>
            )}

            {/* A7. University Affiliation Reconciliation */}
            <CollegeUniversityReconciliationCard college={college} />

            {/* Governance Information Banner */}
            <div className="rounded-xl border border-blue-200/80 dark:border-blue-800/60 bg-blue-50/70 dark:bg-blue-950/30 p-3.5 flex items-start gap-3">
              <Info className="h-4 w-4 text-primary shrink-0 mt-0.5" />
              <p className="text-xs text-content-secondary leading-relaxed">
                The institutional profile is managed by authorized college
                accounts. Administrator assignments are managed exclusively by
                the College Owner. Super Admin can view institutional details
                and manage the college&apos;s operational status.
              </p>
            </div>
          </div>
        </div>
      </div>

      <CollegeStatusTransitionModal
        isOpen={isStatusOpen}
        college={college}
        onClose={() => setIsStatusOpen(false)}
        onReloadRequired={() => refetch()}
      />
    </PageContainer>
  );
};
