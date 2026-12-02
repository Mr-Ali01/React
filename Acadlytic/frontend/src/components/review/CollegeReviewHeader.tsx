import React from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowLeft,
  Building2,
  Calendar,
  CheckCircle2,
  ChevronRight,
  Clock,
  FileText,
  Home,
  Mail,
  Phone,
  User,
} from 'lucide-react';
import type {
  CollegeReviewSummaryResponse,
  DocumentResponse,
  ReviewAdminUserResponse,
} from '@/types';
import { assessDocumentReadiness } from './ReviewDocumentListCard';

interface CollegeReviewHeaderProps {
  college: CollegeReviewSummaryResponse;
  adminUser?: ReviewAdminUserResponse | null;
  documents?: DocumentResponse[];
  onBack: () => void;
}

export const CollegeReviewHeader: React.FC<CollegeReviewHeaderProps> = ({
  college,
  adminUser,
  documents = [],
  onBack,
}) => {
  const collegeName = college.legalName || college.name || 'Unnamed Institution';
  const collegeCode = college.collegeCode || college.code || '—';
  const isPending = college.approvalStatus === 'PENDING';
  const readiness = assessDocumentReadiness(documents);

  const submittedFormatted = college.submittedForReviewAt
    ? new Date(college.submittedForReviewAt).toLocaleString(undefined, {
        day: '2-digit',
        month: 'short',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit',
      })
    : 'Not recorded';

  const revisionLabel =
    college.versionNumber === 1
      ? 'Revision: Initial Submission'
      : college.versionNumber
      ? `Revision: v${college.versionNumber}`
      : 'Revision: —';

  const statusBadge = !isPending
    ? {
        classes:
          'bg-amber-50 text-amber-800 border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800/70',
        label: college.approvalStatus.replace('_', ' '),
        icon: <Clock className="h-3.5 w-3.5" />,
      }
    : readiness.isReadyForApproval
    ? {
        classes:
          'bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800/70',
        label: 'Ready for Decision',
        icon: <CheckCircle2 className="h-3.5 w-3.5" />,
      }
    : {
        classes:
          'bg-amber-50 text-amber-800 border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800/70',
        label: readiness.hasRejectedDocuments
          ? 'Rejected Docs Present'
          : 'Document Review Pending',
        icon: <Clock className="h-3.5 w-3.5" />,
      };

  return (
    <div className="space-y-3 mb-6">
      {/* Breadcrumb + Back Link */}
      <div className="flex flex-wrap items-center justify-between gap-2">
        <nav
          aria-label="Breadcrumb"
          className="flex items-center gap-1.5 text-xs text-content-secondary"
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
            to="/admin/colleges/reviews"
            className="hover:text-content-primary transition-colors"
          >
            Approval Queue
          </Link>
          <ChevronRight className="h-3.5 w-3.5" />
          <span className="font-semibold text-primary">Review Application</span>
        </nav>

        <button
          type="button"
          onClick={onBack}
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-primary hover:text-primary-hover transition-colors"
        >
          <ArrowLeft className="h-3.5 w-3.5" />
          <span>Back to Approval Queue</span>
        </button>
      </div>

      {/* Compact Professional Header Card */}
      <div className="rounded-2xl border border-line bg-surface p-5 shadow-sm flex flex-col lg:flex-row lg:items-center justify-between gap-5">
        <div className="flex items-start gap-3.5 min-w-0">
          <div className="h-12 w-12 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
            <Building2 className="h-6 w-6" />
          </div>
          <div className="min-w-0 space-y-1.5">
            <h1 className="text-xl sm:text-2xl font-bold text-content-primary tracking-tight break-words">
              {collegeName}
            </h1>
            <div className="flex flex-wrap items-center gap-2 text-xs">
              <span className="inline-flex items-center font-mono font-semibold bg-subtle text-content-primary border border-line px-2.5 py-0.5 rounded-md">
                {collegeCode}
              </span>
              <span className="inline-flex items-center gap-1 bg-blue-50 text-blue-700 border border-blue-200 dark:bg-blue-950/50 dark:text-blue-300 dark:border-blue-800/70 px-2.5 py-0.5 rounded-md font-medium">
                <FileText className="h-3 w-3" />
                {revisionLabel}
              </span>
              <span
                className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full font-semibold border ${statusBadge.classes}`}
              >
                {statusBadge.icon}
                {statusBadge.label}
              </span>
            </div>
          </div>
        </div>

        {/* Submission Date & College Owner Contact */}
        <div className="flex flex-wrap items-start gap-6 lg:border-l lg:border-line lg:pl-6 shrink-0 text-xs">
          <div className="space-y-1">
            <p className="flex items-center gap-1.5 text-content-secondary font-medium">
              <Calendar className="h-3.5 w-3.5" />
              <span>Submitted On</span>
            </p>
            <p className="font-semibold text-content-primary">
              {submittedFormatted}
            </p>
          </div>

          {adminUser && (
            <div className="space-y-0.5 min-w-0 max-w-[240px]">
              <p className="flex items-center gap-1.5 text-content-secondary font-medium">
                <User className="h-3.5 w-3.5 shrink-0" />
                <span>College Owner</span>
              </p>
              <p className="font-semibold text-content-primary truncate">
                {adminUser.fullName || 'Registered Owner'}
              </p>
              <p
                className="flex items-center gap-1 text-content-secondary truncate"
                title={adminUser.email}
              >
                <Mail className="h-3 w-3 shrink-0" />
                <span className="truncate">{adminUser.email}</span>
              </p>
              {adminUser.phone && (
                <p className="flex items-center gap-1 text-content-secondary">
                  <Phone className="h-3 w-3 shrink-0" />
                  <span>{adminUser.phone}</span>
                </p>
              )}
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
