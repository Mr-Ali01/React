import React, { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, Building2, ShieldAlert } from 'lucide-react';
import { Alert, Button, Card, ErrorState, LoadingSpinner } from '@/components/ui';
import {
  CollegeStatusTransitionModal,
  getAllowedTargetStatuses,
} from '@/components/colleges';
import { useCollegeDetail } from '@/hooks/useCollegeManagement';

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
      <ErrorState
        title="Invalid College ID"
        message="The requested college identifier is invalid."
      />
    );
  }

  if (isLoading) {
    return (
      <div className="py-12 flex justify-center">
        <LoadingSpinner />
      </div>
    );
  }

  if (isError || !college) {
    return (
      <ErrorState
        title="Failed to load college details"
        message="The college could not be retrieved."
        onRetry={() => refetch()}
      />
    );
  }

  const canManageStatus =
    !college.permanentlyRejected &&
    !college.archivedAt &&
    college.approvalStatus === 'APPROVED' &&
    getAllowedTargetStatuses(college.status).length > 0;

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div className="space-y-1">
          <Link
            to="/admin/colleges"
            className="inline-flex items-center text-sm text-slate-500 hover:text-slate-900"
          >
            <ArrowLeft className="h-4 w-4 mr-1" />
            Back to College Directory
          </Link>
          <div className="flex items-center gap-3">
            <Building2 className="h-6 w-6 text-indigo-600" />
            <h1 className="text-2xl font-bold text-slate-900">{college.name}</h1>
          </div>
          <div className="flex flex-wrap items-center gap-2 text-xs text-slate-500">
            <span className="font-mono bg-slate-100 px-2 py-0.5 rounded text-slate-700">
              {college.code}
            </span>
            <span>Status: {college.status}</span>
            <span>Approval: {college.approvalStatus}</span>
            <span>Version: v{college.version}</span>
            <span>Logo: {college.hasLogo ? 'Configured' : 'None'}</span>
          </div>
        </div>

        <div className="flex flex-wrap gap-2">
          <Button
            variant="outline"
            size="sm"
            onClick={() => setIsStatusOpen(true)}
            disabled={!canManageStatus}
          >
            <ShieldAlert className="h-4 w-4 mr-1.5" />
            Change Status
          </Button>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <Card className="lg:col-span-2 p-6 space-y-4">
          <h2 className="text-lg font-semibold text-slate-900">
            Operational Profile
          </h2>
          <dl className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-sm">
            <div>
              <dt className="text-slate-500">Address Line 1</dt>
              <dd className="font-medium text-slate-900">
                {college.addressLine1 || '—'}
              </dd>
            </div>
            <div>
              <dt className="text-slate-500">Address Line 2</dt>
              <dd className="font-medium text-slate-900">
                {college.addressLine2 || '—'}
              </dd>
            </div>
            <div>
              <dt className="text-slate-500">City / State</dt>
              <dd className="font-medium text-slate-900">
                {[college.city, college.state].filter(Boolean).join(', ') || '—'}
              </dd>
            </div>
            <div>
              <dt className="text-slate-500">Country / Postal Code</dt>
              <dd className="font-medium text-slate-900">
                {[college.country, college.postalCode].filter(Boolean).join(' ') ||
                  '—'}
              </dd>
            </div>
            <div>
              <dt className="text-slate-500">Contact Email</dt>
              <dd className="font-medium text-slate-900">
                {college.contactEmail || '—'}
              </dd>
            </div>
            <div>
              <dt className="text-slate-500">Contact Phone</dt>
              <dd className="font-medium text-slate-900">
                {college.contactPhone || '—'}
              </dd>
            </div>
            <div>
              <dt className="text-slate-500">Website</dt>
              <dd className="font-medium text-slate-900">
                {college.websiteUrl || '—'}
              </dd>
            </div>
            <div>
              <dt className="text-slate-500">Established Year</dt>
              <dd className="font-medium text-slate-900">
                {college.establishedYear ?? '—'}
              </dd>
            </div>
            <div>
              <dt className="text-slate-500">Affiliated University</dt>
              <dd className="font-medium text-slate-900">
                {college.affiliatedUniversityName || '—'}
              </dd>
            </div>
            <div>
              <dt className="text-slate-500">Accreditation</dt>
              <dd className="font-medium text-slate-900">
                {college.accreditationDetails || '—'}
              </dd>
            </div>
          </dl>
        </Card>

        <Card className="p-6 space-y-4">
          <h2 className="text-lg font-semibold text-slate-900">
            Institutional Ownership &amp; Administration
          </h2>

          <div className="space-y-1.5">
            <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-500">
              College Owner
            </h3>
            {college.collegeOwner ? (
              <div className="p-3 bg-slate-50 rounded-lg border border-slate-200 text-sm space-y-1">
                <div className="font-semibold text-slate-900">
                  {college.collegeOwner.fullName}
                </div>
                <div className="text-slate-600">{college.collegeOwner.email}</div>
                <div className="text-xs text-slate-500">
                  Status: {college.collegeOwner.status} •{' '}
                  {college.collegeOwner.emailVerified ? 'Verified' : 'Unverified'}
                </div>
              </div>
            ) : (
              <p className="text-sm text-slate-500 italic">
                No College Owner record found.
              </p>
            )}
          </div>

          <div className="space-y-1.5">
            <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-500">
              Delegated Administrator
            </h3>
            {college.activeAdmin ? (
              <div className="p-3 bg-slate-50 rounded-lg border border-slate-200 text-sm space-y-1">
                <div className="font-semibold text-slate-900">
                  {college.activeAdmin.fullName}
                </div>
                <div className="text-slate-600">{college.activeAdmin.email}</div>
                <div className="text-xs text-slate-500">
                  Status: {college.activeAdmin.status} •{' '}
                  {college.activeAdmin.emailVerified ? 'Verified' : 'Unverified'}
                </div>
              </div>
            ) : (
              <p className="text-sm text-slate-500 italic">
                No delegated College Administrator is currently assigned.
              </p>
            )}
          </div>

          {college.pendingInvitation && (
            <Alert variant="info">
              <div className="text-xs space-y-1">
                <p className="font-semibold">Pending Administrator Invitation</p>
                <p>{college.pendingInvitation.email}</p>
              </div>
            </Alert>
          )}
        </Card>
      </div>

      <CollegeStatusTransitionModal
        isOpen={isStatusOpen}
        college={college}
        onClose={() => setIsStatusOpen(false)}
        onReloadRequired={() => refetch()}
      />
    </div>
  );
};
