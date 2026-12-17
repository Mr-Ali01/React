import React, { useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import {
  AlertCircle,
  ArrowLeft,
  Building2,
  CheckCircle2,
  ClipboardCheck,
  Clock,
  FileText,
  History,
  Info,
  LayoutGrid,
  Mail,
  Phone,
  ShieldCheck,
  User,
  XCircle,
} from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { Button } from '@/components/ui/Button';
import { Alert } from '@/components/ui/Alert';
import { LoadingSpinner } from '@/components/ui/LoadingSpinner';
import {
  assessDocumentReadiness,
  CollegeProfileReviewCard,
  CollegeReviewHeader,
  MANDATORY_DOCUMENT_CATEGORIES,
  ReviewAdminUserCard,
  ReviewDecisionModal,
  ReviewDecisionPanel,
  ReviewDocumentListCard,
  RevisionHistoryTimelineCard,
} from '@/components/review';
import { CollegeUniversityReconciliationCard } from '@/components/central-academic/CollegeUniversityReconciliationCard';
import { useCollegeDetail } from '@/hooks/useCollegeManagement';
import { useReviewDetail } from '@/hooks/useCollegeReview';
import type { StructuredCorrectionDraftItem } from '@/components/review/StructuredCorrectionBuilder';
import type { ReviewDecisionAction, ReviewDecisionResponse } from '@/types';

export const CollegeReviewDetailPage: React.FC = () => {
  const { collegeId } = useParams<{ collegeId: string }>();
  const navigate = useNavigate();

  const id = Number(collegeId);
  const isValidId = !isNaN(id) && id > 0;

  const { data, isLoading, error, refetch } = useReviewDetail(isValidId ? id : 0);
  const { data: superAdminCollegeDetail } = useCollegeDetail(isValidId ? id : 0);

  // Workspace Tab state
  const [activeTab, setActiveTab] = useState<'workspace' | 'details'>(
    'workspace'
  );

  // Modal & Action states
  const [activeAction, setActiveAction] = useState<ReviewDecisionAction | null>(
    null
  );
  const [isModalOpen, setIsModalOpen] = useState(false);
  const [preparedCorrections, setPreparedCorrections] = useState<
    StructuredCorrectionDraftItem[]
  >([]);

  // Stale Conflict & Success feedback states
  const [staleConflict, setStaleConflict] = useState(false);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);
  const [decisionCompleted, setDecisionCompleted] = useState<{
    action: ReviewDecisionAction;
    message: string;
    collegeName: string;
  } | null>(null);
  console.log("just a test");
  console.log("just a test");

  const handleBackToQueue = () => {
    navigate('/admin/colleges/reviews');
  };

  const handleOpenDecisionModal = (action: ReviewDecisionAction) => {
    setActiveAction(action);
    setIsModalOpen(true);
  };

  const handleCloseDecisionModal = () => {
    setIsModalOpen(false);
    setActiveAction(null);
  };

  const handlePrepareReplacement = (item: StructuredCorrectionDraftItem) => {
    setPreparedCorrections((prev) => {
      const existingIdx = prev.findIndex(
        (existing) =>
          existing.targetType === 'DOCUMENT_ISSUE' &&
          existing.targetDocumentId !== undefined &&
          existing.targetDocumentId === item.targetDocumentId
      );
      if (existingIdx >= 0) {
        return prev.map((existing, idx) =>
          idx === existingIdx ? item : existing
        );
      }
      return [...prev, item];
    });
    setActiveAction('REQUEST_ACTION');
    setIsModalOpen(true);
  };

  const handleDecisionSuccess = (response: ReviewDecisionResponse) => {
    const resolvedAction: ReviewDecisionAction =
      response.action || activeAction || 'APPROVE';
    setIsModalOpen(false);
    setActiveAction(null);
    setPreparedCorrections([]);
    setStaleConflict(false);
    setSuccessMessage(
      response.message || `Decision ${resolvedAction} recorded successfully.`
    );
    setDecisionCompleted({
      action: resolvedAction,
      message:
        response.message ||
        `Review decision ${resolvedAction} recorded successfully.`,
      collegeName: data?.college?.legalName || 'College Application',
    });
    // Do NOT call refetch() - the application is no longer awaiting review!
  };

  const handleStaleConflict = () => {
    setStaleConflict(true);
    refetch();
  };

  if (!isValidId) {
    return (
      <PageContainer title="Invalid Review Request">
        <Alert variant="error" title="Invalid College ID">
          The requested college review identifier is malformed.
        </Alert>
        <div className="mt-4">
          <Button variant="outline" onClick={handleBackToQueue}>
            <ArrowLeft className="h-4 w-4 mr-1.5" />
            Back to Approval Queue
          </Button>
        </div>
      </PageContainer>
    );
  }

  // Authoritative decision success confirmation view (prevents post-decision 409 refetch)
  if (decisionCompleted) {
    const isApproval = decisionCompleted.action === 'APPROVE';
    const isActionReq = decisionCompleted.action === 'REQUEST_ACTION';

    return (
      <PageContainer title="Review Decision Completed" maxWidth="5xl">
        <div className="bg-surface border border-line rounded-2xl shadow-sm p-8 text-center space-y-6 my-6">
          <div className="inline-flex p-4 rounded-full bg-emerald-100 dark:bg-emerald-950/60 text-emerald-600 dark:text-emerald-400">
            <CheckCircle2 className="h-12 w-12" />
          </div>
          <div className="space-y-2">
            <h2 className="text-2xl font-bold text-content-primary tracking-tight">
              {isApproval
                ? 'College Registration Application Approved!'
                : isActionReq
                ? 'Corrections Requested Successfully'
                : 'College Application Rejected'}
            </h2>
            <p className="text-sm text-content-secondary max-w-lg mx-auto leading-relaxed">
              {decisionCompleted.message}
            </p>
          </div>

          <div className="bg-subtle/60 border border-line rounded-xl p-4 text-xs text-content-secondary max-w-md mx-auto text-left space-y-2">
            <div className="flex justify-between gap-2">
              <span>Institution:</span>
              <span className="font-semibold text-content-primary">
                {decisionCompleted.collegeName}
              </span>
            </div>
            <div className="flex justify-between gap-2">
              <span>Decision Recorded:</span>
              <span className="font-semibold text-content-primary">
                {decisionCompleted.action}
              </span>
            </div>
            <div className="flex justify-between gap-2">
              <span>Review Queue Status:</span>
              <span className="font-semibold text-emerald-600 dark:text-emerald-400">
                Removed from Pending Review Queue
              </span>
            </div>
          </div>

          <div className="pt-2 flex justify-center gap-3">
            <Button
              variant="primary"
              onClick={handleBackToQueue}
              className="inline-flex items-center gap-2"
            >
              <ArrowLeft className="h-4 w-4" />
              Return to Approval Queue
            </Button>
          </div>
        </div>
      </PageContainer>
    );
  }

  if (isLoading) {
    return (
      <PageContainer maxWidth="7xl">
        <div className="flex flex-col items-center justify-center p-20">
          <LoadingSpinner size="lg" />
          <p className="mt-3 text-sm text-content-secondary font-medium">
            Fetching institutional review dossier...
          </p>
        </div>
      </PageContainer>
    );
  }

  if (error || !data) {
    return (
      <PageContainer title="Application Review Error" maxWidth="5xl">
        <Alert variant="error" title="Failed to Load College Application">
          The application details could not be retrieved. The college may not exist or is no longer awaiting review.
        </Alert>
        <div className="mt-4">
          <Button variant="outline" onClick={handleBackToQueue}>
            <ArrowLeft className="h-4 w-4 mr-1.5" />
            Back to Approval Queue
          </Button>
        </div>
      </PageContainer>
    );
  }

  const {
    college,
    adminUser,
    activeDocuments,
    currentRevision,
    submittedRevisions,
    reviewHistory,
  } = data;

  const docs = activeDocuments ?? [];
  const readiness = assessDocumentReadiness(docs);
  const mandatoryPresentCount = MANDATORY_DOCUMENT_CATEGORIES.filter((cat) =>
    docs.some((d) => d.documentCategory === cat)
  ).length;
  const additionalDocsCount = docs.filter(
    (d) => !MANDATORY_DOCUMENT_CATEGORIES.includes(d.documentCategory)
  ).length;

  const hasInstitutionalInfo = Boolean(
    currentRevision?.legalName &&
      currentRevision?.addressLine1 &&
      currentRevision?.city &&
      currentRevision?.contactPhone
  );

  const locationSummary = [
    currentRevision?.city,
    currentRevision?.state,
    currentRevision?.country,
  ]
    .filter(Boolean)
    .join(', ');

  const checklistCompletedCount =
    (hasInstitutionalInfo ? 1 : 0) +
    (readiness.hasMandatoryDocuments ? 1 : 0) +
    (readiness.isReadyForApproval ? 1 : 0);

  return (
    <PageContainer maxWidth="7xl">
      {/* Compact Application Header */}
      <CollegeReviewHeader
        college={college}
        adminUser={adminUser}
        documents={docs}
        onBack={handleBackToQueue}
      />

      {/* Stale Version Concurrency Alert */}
      {staleConflict && (
        <div className="mb-5">
          <Alert
            variant="warning"
            title="Application Details Updated by Concurrent Process"
            onClose={() => setStaleConflict(false)}
          >
            The application details or review version were updated while you were inspecting this dossier. The latest data has been refreshed below. Please review the updated information carefully before initiating a new decision.
          </Alert>
        </div>
      )}

      {/* Decision Success Notification */}
      {successMessage && (
        <div className="mb-5">
          <Alert
            variant="success"
            title="Review Decision Recorded"
            onClose={() => setSuccessMessage(null)}
          >
            {successMessage}
          </Alert>
        </div>
      )}

      <div className="space-y-6">
        {/* Prominent Final Application Decision Bar */}
        <ReviewDecisionPanel
          college={college}
          documents={docs}
          onOpenModal={handleOpenDecisionModal}
        />

        {/* Workspace Tabs */}
        <div
          role="tablist"
          aria-label="Application review sections"
          className="border-b border-line flex items-center gap-6"
        >
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'workspace'}
            onClick={() => setActiveTab('workspace')}
            className={`inline-flex items-center gap-2 pb-3 text-sm font-semibold border-b-2 transition-colors ${
              activeTab === 'workspace'
                ? 'border-primary text-primary'
                : 'border-transparent text-content-secondary hover:text-content-primary'
            }`}
          >
            <LayoutGrid className="h-4 w-4" />
            <span>Application Review Workspace</span>
          </button>

          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'details'}
            onClick={() => setActiveTab('details')}
            className={`inline-flex items-center gap-2 pb-3 text-sm font-semibold border-b-2 transition-colors ${
              activeTab === 'details'
                ? 'border-primary text-primary'
                : 'border-transparent text-content-secondary hover:text-content-primary'
            }`}
          >
            <Info className="h-4 w-4" />
            <span>Application Details</span>
          </button>
        </div>

        {activeTab === 'workspace' ? (
          /* =============================================================
             TAB 1: 2-Column Application Review Workspace
             ============================================================= */
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
            {/* Left Column: Document Review & Verification */}
            <div className="lg:col-span-8 space-y-6">
              <ReviewDocumentListCard
                collegeId={college.id ?? college.collegeId}
                documents={docs}
                collegeApprovalStatus={college.approvalStatus}
                onRefresh={refetch}
                onPrepareReplacement={handlePrepareReplacement}
              />
            </div>

            {/* Right Column: Application Context Cards */}
            <div className="lg:col-span-4 space-y-5">
              {/* 1. Application Summary */}
              <div className="rounded-2xl border border-line bg-surface p-5 shadow-sm space-y-3">
                <div className="flex items-center gap-2 pb-2.5 border-b border-line">
                  <FileText className="h-4 w-4 text-primary" />
                  <h3 className="text-sm font-semibold text-content-primary">
                    Application Summary
                  </h3>
                </div>
                <dl className="divide-y divide-line text-xs">
                  <div className="py-2 flex items-center justify-between gap-2">
                    <dt className="text-content-secondary">Revision Reference</dt>
                    <dd className="font-mono font-semibold text-content-primary">
                      {college.registrationId
                        ? `REG-${college.registrationId}`
                        : '—'}
                    </dd>
                  </div>
                  <div className="py-2 flex items-center justify-between gap-2">
                    <dt className="text-content-secondary">Current Revision</dt>
                    <dd className="font-semibold text-content-primary">
                      {college.versionNumber === 1
                        ? 'Initial Submission (v1)'
                        : college.versionNumber
                        ? `Revision v${college.versionNumber}`
                        : '—'}
                    </dd>
                  </div>
                  <div className="py-2 flex items-center justify-between gap-2">
                    <dt className="text-content-secondary">Overall Status</dt>
                    <dd>
                      {readiness.isReadyForApproval ? (
                        <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800/70">
                          Ready for Decision
                        </span>
                      ) : (
                        <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-semibold bg-amber-50 text-amber-800 border border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800/70">
                          {college.approvalStatus.replace('_', ' ')}
                        </span>
                      )}
                    </dd>
                  </div>
                  <div className="py-2 flex items-center justify-between gap-2">
                    <dt className="text-content-secondary">
                      Document Verification
                    </dt>
                    <dd className="font-semibold text-content-primary">
                      {readiness.acceptedCount} of {readiness.totalDocuments}{' '}
                      Accepted
                    </dd>
                  </div>
                </dl>
              </div>

              {/* 2. Institutional Profile (Snapshot) */}
              <div className="rounded-2xl border border-line bg-surface p-5 shadow-sm space-y-3">
                <div className="flex items-center justify-between gap-2 pb-2.5 border-b border-line">
                  <div className="flex items-center gap-2">
                    <Building2 className="h-4 w-4 text-primary" />
                    <h3 className="text-sm font-semibold text-content-primary">
                      Institutional Profile (Snapshot)
                    </h3>
                  </div>
                  <button
                    type="button"
                    onClick={() => setActiveTab('details')}
                    className="text-xs font-semibold text-primary hover:underline shrink-0"
                  >
                    View Full Details
                  </button>
                </div>

                <dl className="divide-y divide-line text-xs">
                  <div className="py-2 grid grid-cols-12 gap-2">
                    <dt className="col-span-5 text-content-secondary">
                      College Name
                    </dt>
                    <dd className="col-span-7 font-medium text-content-primary break-words">
                      {currentRevision?.legalName || college.legalName || '—'}
                    </dd>
                  </div>
                  <div className="py-2 grid grid-cols-12 gap-2 items-center">
                    <dt className="col-span-5 text-content-secondary">
                      College Code
                    </dt>
                    <dd className="col-span-7">
                      <span className="font-mono font-semibold text-content-primary bg-subtle px-2 py-0.5 rounded border border-line">
                        {college.collegeCode || college.code || '—'}
                      </span>
                    </dd>
                  </div>
                  <div className="py-2 grid grid-cols-12 gap-2">
                    <dt className="col-span-5 text-content-secondary">
                      Affiliated University
                    </dt>
                    <dd className="col-span-7 font-medium text-content-primary break-words">
                      {currentRevision?.affiliatedUniversityName || 'Not specified'}
                    </dd>
                  </div>
                  <div className="py-2 grid grid-cols-12 gap-2">
                    <dt className="col-span-5 text-content-secondary">Location</dt>
                    <dd className="col-span-7 font-medium text-content-primary break-words">
                      {locationSummary || 'Not specified'}
                    </dd>
                  </div>
                </dl>
              </div>

              {/* 3. University Affiliation Reconciliation */}
              {superAdminCollegeDetail && (
                <CollegeUniversityReconciliationCard college={superAdminCollegeDetail} />
              )}

              {/* 4. College Owner Information */}
              <div className="rounded-2xl border border-line bg-surface p-5 shadow-sm space-y-3">
                <div className="flex items-center gap-2 pb-2.5 border-b border-line">
                  <User className="h-4 w-4 text-primary" />
                  <h3 className="text-sm font-semibold text-content-primary">
                    College Owner Information
                  </h3>
                </div>
                {adminUser ? (
                  <dl className="divide-y divide-line text-xs">
                    <div className="py-2 flex items-center justify-between gap-2">
                      <dt className="text-content-secondary">Owner Name</dt>
                      <dd className="font-semibold text-content-primary text-right">
                        {adminUser.fullName || 'Not specified'}
                      </dd>
                    </div>
                    <div className="py-2 flex items-center justify-between gap-2">
                      <dt className="text-content-secondary flex items-center gap-1">
                        <Mail className="h-3.5 w-3.5" />
                        <span>Email</span>
                      </dt>
                      <dd
                        className="font-medium text-content-primary truncate max-w-[190px]"
                        title={adminUser.email}
                      >
                        {adminUser.email}
                      </dd>
                    </div>
                    {adminUser.phone && (
                      <div className="py-2 flex items-center justify-between gap-2">
                        <dt className="text-content-secondary flex items-center gap-1">
                          <Phone className="h-3.5 w-3.5" />
                          <span>Phone</span>
                        </dt>
                        <dd className="font-medium text-content-primary">
                          {adminUser.phone}
                        </dd>
                      </div>
                    )}
                    <div className="py-2 flex items-center justify-between gap-2">
                      <dt className="text-content-secondary flex items-center gap-1">
                        <ShieldCheck className="h-3.5 w-3.5" />
                        <span>Email Status</span>
                      </dt>
                      <dd>
                        {adminUser.emailVerified ? (
                          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800/70">
                            <CheckCircle2 className="h-3 w-3" />
                            Verified
                          </span>
                        ) : (
                          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold bg-amber-50 text-amber-800 border border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800/70">
                            <AlertCircle className="h-3 w-3" />
                            Unverified
                          </span>
                        )}
                      </dd>
                    </div>
                  </dl>
                ) : (
                  <p className="text-xs text-content-secondary">
                    College Owner details unavailable.
                  </p>
                )}
              </div>

              {/* 4. Readiness Checklist */}
              <div className="rounded-2xl border border-line bg-surface p-5 shadow-sm space-y-3">
                <div className="flex items-center justify-between gap-2 pb-2.5 border-b border-line">
                  <div className="flex items-center gap-2">
                    <ClipboardCheck className="h-4 w-4 text-primary" />
                    <h3 className="text-sm font-semibold text-content-primary">
                      Readiness Checklist
                    </h3>
                  </div>
                  <span className="text-xs font-semibold text-content-secondary">
                    {checklistCompletedCount} of 3 Completed
                  </span>
                </div>

                <div className="space-y-2.5 text-xs">
                  <div className="flex items-center justify-between gap-2">
                    <span className="flex items-center gap-2 text-content-primary font-medium">
                      {hasInstitutionalInfo ? (
                        <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400 shrink-0" />
                      ) : (
                        <Clock className="h-4 w-4 text-amber-600 dark:text-amber-400 shrink-0" />
                      )}
                      <span>Institutional Information</span>
                    </span>
                    <span
                      className={`font-semibold ${
                        hasInstitutionalInfo
                          ? 'text-emerald-600 dark:text-emerald-400'
                          : 'text-amber-600 dark:text-amber-400'
                      }`}
                    >
                      {hasInstitutionalInfo ? 'Completed' : 'Incomplete'}
                    </span>
                  </div>

                  <div className="flex items-center justify-between gap-2">
                    <span className="flex items-center gap-2 text-content-primary font-medium">
                      {readiness.hasMandatoryDocuments ? (
                        <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400 shrink-0" />
                      ) : (
                        <XCircle className="h-4 w-4 text-rose-600 dark:text-rose-400 shrink-0" />
                      )}
                      <span>Mandatory Docs ({mandatoryPresentCount}/2)</span>
                    </span>
                    <span
                      className={`font-semibold ${
                        readiness.hasMandatoryDocuments
                          ? 'text-emerald-600 dark:text-emerald-400'
                          : 'text-rose-600 dark:text-rose-400'
                      }`}
                    >
                      {readiness.hasMandatoryDocuments ? 'Uploaded' : 'Missing'}
                    </span>
                  </div>

                  {additionalDocsCount > 0 && (
                    <div className="flex items-center justify-between gap-2">
                      <span className="flex items-center gap-2 text-content-primary font-medium">
                        <Info className="h-4 w-4 text-primary shrink-0" />
                        <span>Additional Docs ({additionalDocsCount})</span>
                      </span>
                      <span className="text-content-secondary font-medium">
                        Attached
                      </span>
                    </div>
                  )}

                  <div className="flex items-center justify-between gap-2">
                    <span className="flex items-center gap-2 text-content-primary font-medium">
                      {readiness.isReadyForApproval ? (
                        <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400 shrink-0" />
                      ) : readiness.hasRejectedDocuments ? (
                        <XCircle className="h-4 w-4 text-rose-600 dark:text-rose-400 shrink-0" />
                      ) : (
                        <Clock className="h-4 w-4 text-amber-600 dark:text-amber-400 shrink-0" />
                      )}
                      <span>Final Approval Readiness</span>
                    </span>
                    <span
                      className={`font-semibold ${
                        readiness.isReadyForApproval
                          ? 'text-emerald-600 dark:text-emerald-400'
                          : readiness.hasRejectedDocuments
                          ? 'text-rose-600 dark:text-rose-400'
                          : 'text-amber-600 dark:text-amber-400'
                      }`}
                    >
                      {readiness.isReadyForApproval
                        ? 'Ready'
                        : readiness.hasRejectedDocuments
                        ? 'Corrections Needed'
                        : 'Pending Verification'}
                    </span>
                  </div>
                </div>
              </div>

              {/* 5. Revision & Decision History */}
              <div className="rounded-2xl border border-line bg-surface p-5 shadow-sm space-y-3">
                <div className="flex items-center justify-between gap-2 pb-2.5 border-b border-line">
                  <div className="flex items-center gap-2">
                    <History className="h-4 w-4 text-primary" />
                    <h3 className="text-sm font-semibold text-content-primary">
                      Revision History
                    </h3>
                  </div>
                  <button
                    type="button"
                    onClick={() => setActiveTab('details')}
                    className="text-xs font-semibold text-primary hover:underline"
                  >
                    View All
                  </button>
                </div>

                {submittedRevisions.length === 0 && reviewHistory.length === 0 ? (
                  <p className="text-xs text-content-secondary py-2">
                    No prior revision decisions recorded.
                  </p>
                ) : (
                  <div className="relative space-y-3.5 pl-1">
                    {submittedRevisions.slice(0, 3).map((rev, idx) => {
                      const isCurrent =
                        rev.versionNumber === college.versionNumber;
                      return (
                        <div
                          key={rev.id ?? idx}
                          className="relative flex items-start justify-between gap-2 text-xs"
                        >
                          <div className="flex items-start gap-2.5 min-w-0">
                            <span
                              className={`mt-1 h-2.5 w-2.5 rounded-full shrink-0 ${
                                isCurrent
                                  ? 'bg-primary ring-4 ring-blue-100 dark:ring-blue-950/60'
                                  : 'bg-content-secondary/40'
                              }`}
                            />
                            <div className="min-w-0">
                              <p className="font-semibold text-content-primary">
                                {rev.versionNumber === 1
                                  ? 'Initial Submission'
                                  : `Revision v${rev.versionNumber}`}
                              </p>
                              <p className="text-[11px] text-content-secondary">
                                {rev.submittedForReviewAt
                                  ? new Date(
                                      rev.submittedForReviewAt
                                    ).toLocaleString()
                                  : 'Submitted'}
                              </p>
                            </div>
                          </div>
                          {isCurrent && (
                            <span className="px-2 py-0.5 rounded bg-subtle text-[10px] font-semibold text-content-primary border border-line shrink-0">
                              Current
                            </span>
                          )}
                        </div>
                      );
                    })}
                  </div>
                )}
              </div>
            </div>
          </div>
        ) : (
          /* =============================================================
             TAB 2: Read-Only Application Details
             ============================================================= */
          <div className="space-y-6">
            <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
              <CollegeProfileReviewCard profile={currentRevision} />
              <ReviewAdminUserCard adminUser={adminUser} />
            </div>

            <RevisionHistoryTimelineCard reviewHistory={reviewHistory} />
          </div>
        )}
      </div>

      {/* Decision Workflow Modal (B4) */}
      <ReviewDecisionModal
        isOpen={isModalOpen}
        onClose={handleCloseDecisionModal}
        action={activeAction}
        college={college}
        documents={docs}
        currentProfile={currentRevision}
        initialCorrectionItems={preparedCorrections}
        onCorrectionItemsChange={setPreparedCorrections}
        onDecisionSuccess={handleDecisionSuccess}
        onStaleConflict={handleStaleConflict}
      />
    </PageContainer>
  );
};
