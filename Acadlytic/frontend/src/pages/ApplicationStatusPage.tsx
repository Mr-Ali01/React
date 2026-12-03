import React, { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useQueryClient } from '@tanstack/react-query';
import {
  AlertCircle,
  ArrowRight,
  Ban,
  Building2,
  CheckCircle2,
  ChevronRight,
  ClipboardCheck,
  Clock,
  Download,
  Eye,
  FileCheck2,
  FileEdit,
  FileText,
  History,
  Home,
  Hourglass,
  Info,
  LayoutGrid,
  Lock,
  MapPin,
  MinusCircle,
  Pencil,
  Send,
  XCircle,
} from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { LoadingSpinner } from '@/components/ui/LoadingSpinner';
import { ErrorState } from '@/components/ui/ErrorState';
import { Button } from '@/components/ui/Button';
import { Alert } from '@/components/ui/Alert';
import { Modal } from '@/components/ui/Modal';
import { ResendVerificationButton } from '@/components/verification/ResendVerificationButton';
import { SuspendedCollegeCard } from '@/components/activation/SuspendedCollegeCard';
import {
  DOCUMENT_CATEGORY_LABELS,
  formatBytes,
  ReviewFeedbackCard,
  RevisionHistoryDrawer,
  SubmitApplicationModal,
} from '@/components/onboarding';
import { useAuthStore } from '@/stores/authStore';
import { authService } from '@/services/authService';
import { onboardingService } from '@/services/onboardingService';
import { queryKeys } from '@/services/queryKeys';
import {
  isApplicationFrozenInReview,
  isDraftEditable,
  useCreateCorrectionDraft,
  useMyApplication,
  useSubmitApplication,
} from '@/hooks/useOnboarding';
import {
  CorrectionRequestDto,
  DocumentCategory,
  DocumentResponse,
} from '@/types';
import { isApiError } from '@/services/api';
import { computeDocumentRequirements } from '@/utils/documentRequirements';

interface DocumentRowSpec {
  category: DocumentCategory;
  label: string;
  isMandatory: boolean;
}

const ALL_DOCUMENT_CATEGORIES: DocumentRowSpec[] = [
  {
    category: 'UNIVERSITY_AFFILIATION_CERTIFICATE',
    label: 'University Affiliation Certificate',
    isMandatory: true,
  },
  {
    category: 'AUTHORIZED_SIGNATORY_ID',
    label: 'Authorized Signatory ID',
    isMandatory: true,
  },
  {
    category: 'INSTITUTION_REGISTRATION_PROOF',
    label: 'Institution Registration Proof',
    isMandatory: false,
  },
  {
    category: 'INSTITUTIONAL_AUTHORIZATION_LETTER',
    label: 'Institutional Authorization Letter',
    isMandatory: false,
  },
  {
    category: 'ADDITIONAL_SUPPORTING_DOCUMENT',
    label: 'Additional Supporting Document',
    isMandatory: false,
  },
];

export const ApplicationStatusPage: React.FC = () => {
  const { user } = useAuthStore();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const [activeTab, setActiveTab] = useState<'overview' | 'history'>('overview');
  const [isSubmitModalOpen, setIsSubmitModalOpen] = useState(false);
  const [isHistoryDrawerOpen, setIsHistoryDrawerOpen] = useState(false);
  const [actionError, setActionError] = useState<string | null>(null);
  const [isTransitioning, setIsTransitioning] = useState(false);

  // Authenticated document preview state
  const [previewDoc, setPreviewDoc] = useState<DocumentResponse | null>(null);
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [previewMime, setPreviewMime] = useState<string>('');
  const [isLoadingPreview, setIsLoadingPreview] = useState(false);
  const [previewError, setPreviewError] = useState<string | null>(null);
  const [downloadingId, setDownloadingId] = useState<number | null>(null);

  const isApproved = user?.collegeApprovalStatus === 'APPROVED';
  const isActive = user?.collegeStatus === 'ACTIVE';
  const isUnlocked = user?.managementUnlocked === true;

  const {
    data: application,
    isLoading,
    isError,
    error,
    refetch,
  } = useMyApplication();

  // Live approval synchronization
  useEffect(() => {
    if (
      application?.college?.approvalStatus === 'APPROVED' &&
      application?.college?.status === 'ACTIVE' &&
      !isTransitioning
    ) {
      setIsTransitioning(true);
      authService
        .getMe()
        .then((freshUser) => {
          useAuthStore.getState().setUser(freshUser);
          queryClient.invalidateQueries({
            queryKey: queryKeys.auth.currentUser(),
          });
          navigate('/college/dashboard', { replace: true });
        })
        .catch((err) => {
          setIsTransitioning(false);
          setActionError(
            isApiError(err)
              ? err.message
              : 'Failed to synchronize account authorization. Please refresh.'
          );
        });
    }
  }, [
    application?.college?.approvalStatus,
    application?.college?.status,
    isTransitioning,
    navigate,
    queryClient,
  ]);

  useEffect(() => {
    if (isApproved && isActive && isUnlocked) {
      navigate('/college/dashboard', { replace: true });
    }
  }, [isApproved, isActive, isUnlocked, navigate]);

  useEffect(() => {
    return () => {
      if (previewUrl) {
        window.URL.revokeObjectURL(previewUrl);
      }
    };
  }, [previewUrl]);

  const { mutate: createCorrectionDraft, isPending: isStartingCorrection } =
    useCreateCorrectionDraft();
  const { mutate: submitApplication, isPending: isSubmittingApplication } =
    useSubmitApplication();

  const isEmailVerified = Boolean(
    user?.emailVerified ?? application?.checklist?.emailVerified ?? false
  );

  if (isApproved && isActive && isUnlocked) {
    return (
      <PageContainer maxWidth="7xl">
        <div className="py-24 flex flex-col items-center justify-center gap-3">
          <LoadingSpinner size="lg" />
          <p className="text-sm text-content-secondary font-medium">
            Redirecting to College Dashboard...
          </p>
        </div>
      </PageContainer>
    );
  }

  const isSuspendedOrInactive =
    isApiError(error) &&
    (error.errorCode === 'COLLEGE_SUSPENDED' ||
      error.errorCode === 'COLLEGE_INACTIVE');

  if (isSuspendedOrInactive && isApiError(error)) {
    return (
      <PageContainer maxWidth="5xl">
        <SuspendedCollegeCard
          status={error.errorCode}
          errorMessage={error.message}
        />
      </PageContainer>
    );
  }

  const isPermanentRejection =
    isApiError(error) &&
    error.errorCode === 'REGISTRATION_PERMANENTLY_REJECTED';

  if (isPermanentRejection) {
    return (
      <PageContainer maxWidth="5xl">
        <div className="bg-surface border border-rose-200 dark:border-rose-800/60 rounded-2xl shadow-sm p-8 text-center space-y-5 my-8">
          <div className="inline-flex p-3 rounded-full bg-rose-100 dark:bg-rose-950/60 text-rose-600 dark:text-rose-400">
            <Ban className="h-10 w-10" />
          </div>
          <div className="space-y-2">
            <h2 className="text-2xl font-bold text-content-primary tracking-tight">
              Registration Application Permanently Rejected
            </h2>
            <p className="text-sm text-content-secondary max-w-lg mx-auto leading-relaxed">
              This college registration application has been permanently rejected or has exhausted all available resubmission attempts.
            </p>
          </div>
          <div className="pt-2">
            <Button
              variant="outline"
              onClick={() => (window.location.href = '/auth/login')}
              className="text-xs"
            >
              Return to Login
            </Button>
          </div>
        </div>
      </PageContainer>
    );
  }

  if (isTransitioning) {
    return (
      <PageContainer maxWidth="5xl">
        <div className="bg-surface border border-emerald-200 dark:border-emerald-800/60 rounded-2xl shadow-sm p-12 text-center space-y-4 my-8">
          <div className="inline-flex p-4 rounded-full bg-emerald-100 dark:bg-emerald-950/60 text-emerald-600 dark:text-emerald-400">
            <CheckCircle2 className="h-12 w-12 animate-pulse" />
          </div>
          <h2 className="text-2xl font-bold text-content-primary tracking-tight">
            Application Approved!
          </h2>
          <p className="text-sm text-content-secondary max-w-md mx-auto leading-relaxed">
            Your institution registration has been officially approved. Synchronizing credentials and redirecting to your active College Dashboard...
          </p>
          <div className="pt-2 flex justify-center">
            <LoadingSpinner size="md" />
          </div>
        </div>
      </PageContainer>
    );
  }

  const handleStartCorrection = () => {
    setActionError(null);
    createCorrectionDraft(undefined, {
      onError: (err: unknown) => {
        setActionError(
          isApiError(err)
            ? err.message || 'Failed to initialize correction draft.'
            : 'An unexpected error occurred. Please try again.'
        );
      },
    });
  };

  const handleConfirmSubmit = () => {
    setActionError(null);
    submitApplication(
      {
        expectedDraftVersion:
          application?.currentRevision?.draftVersion ?? 0,
      },
      {
      onSuccess: () => setIsSubmitModalOpen(false),
      onError: (err: unknown) => {
        setActionError(
          isApiError(err)
            ? err.message || 'Failed to submit application.'
            : 'An unexpected error occurred. Please try again.'
        );
      },
    });
  };

  const handlePreview = async (doc: DocumentResponse) => {
    setPreviewDoc(doc);
    setIsLoadingPreview(true);
    setPreviewError(null);
    try {
      const { url, mimeType } = await onboardingService.getDocumentPreviewUrl(doc.id);
      setPreviewUrl(url);
      setPreviewMime(mimeType || doc.mimeType);
    } catch {
      setPreviewError('Unable to load document preview. Please try downloading instead.');
    } finally {
      setIsLoadingPreview(false);
    }
  };

  const handleClosePreview = () => {
    if (previewUrl) window.URL.revokeObjectURL(previewUrl);
    setPreviewDoc(null);
    setPreviewUrl(null);
    setPreviewMime('');
    setPreviewError(null);
  };

  const handleDownload = async (doc: DocumentResponse) => {
    try {
      setDownloadingId(doc.id);
      await onboardingService.downloadDocument(doc.id, doc.originalFilename);
    } finally {
      setDownloadingId(null);
    }
  };

  const currentRevision = application?.currentRevision;
  const isDraft = isDraftEditable(currentRevision);
  const isFrozen = isApplicationFrozenInReview(
    currentRevision,
    application?.checklist
  );
  const isInitialDraft =
    isDraft &&
    currentRevision?.status === 'PENDING' &&
    currentRevision.versionNumber === 1;
  const isCorrectionDraft =
    isDraft && Boolean(currentRevision && currentRevision.versionNumber > 1);

  const correctionRequests =
    (application as { correctionRequests?: CorrectionRequestDto[] } | undefined)
      ?.correctionRequests ?? [];

  const mandatoryDocsCount =
    application?.activeDocuments.filter(
      (d) =>
        d.documentCategory === 'UNIVERSITY_AFFILIATION_CERTIFICATE' ||
        d.documentCategory === 'AUTHORIZED_SIGNATORY_ID'
    ).length ?? 0;

  const hasProfileCompleted = Boolean(
    currentRevision?.profile?.addressLine1 &&
      currentRevision?.profile?.city &&
      currentRevision?.profile?.contactPhone
  );

  const canSubmit = Boolean(
    application?.checklist?.canSubmitForReview &&
      isDraft &&
      !isFrozen &&
      isEmailVerified
  );

  const canStartCorrection = Boolean(
    (currentRevision?.status === 'ACTION_REQUIRED' ||
      currentRevision?.status === 'REJECTED') &&
      !currentRevision?.isDraft &&
      application?.checklist?.canStartCorrectionDraft
  );

  // Submitted revisions only (for authentic submission history & timeline)
  const submittedRevisions =
    application?.revisionHistory.filter((rev) =>
      Boolean(rev.submittedForReviewAt)
    ) ?? [];

  // UX-BD-13..16: Compute visible categories and required document readiness
  const docReqs = computeDocumentRequirements(
    application?.activeDocuments ?? [],
    correctionRequests,
    application?.checklist
  );
  const requestedDocCategories = docReqs.requestedAdditionalCategories;
  const requiredCategories = docReqs.requiredCategories;
  const uploadedRequiredCount = docReqs.satisfiedRequiredCount;
  const docProgressPercent = docReqs.requiredCompletionPercent;
  const visibleDocumentRows = ALL_DOCUMENT_CATEGORIES.filter(
    (spec) =>
      spec.isMandatory ||
      docReqs.visibleAdditionalCategories.includes(spec.category)
  );

  const formattedSubmittedAt = currentRevision?.submittedForReviewAt
    ? new Date(currentRevision.submittedForReviewAt).toLocaleString(undefined, {
        day: '2-digit',
        month: 'short',
        year: 'numeric',
        hour: 'numeric',
        minute: '2-digit',
      })
    : null;

  const renderDocStatusBadge = (
    spec: DocumentRowSpec,
    doc?: DocumentResponse
  ) => {
    if (!doc) {
      if (spec.isMandatory || requestedDocCategories.includes(spec.category)) {
        return (
          <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-medium bg-amber-50 text-amber-800 border border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800/70">
            <AlertCircle className="h-3.5 w-3.5" />
            Not Uploaded
          </span>
        );
      }
      return (
        <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-medium bg-subtle text-content-secondary border border-line">
          <MinusCircle className="h-3.5 w-3.5" />
          Optional / Not Applicable
        </span>
      );
    }

    if (doc.verificationStatus === 'ACCEPTED') {
      return (
        <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-medium bg-emerald-50 text-emerald-700 border border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800/70">
          <CheckCircle2 className="h-3.5 w-3.5" />
          Accepted
        </span>
      );
    }
    if (doc.verificationStatus === 'REJECTED') {
      return (
        <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-medium bg-rose-50 text-rose-700 border border-rose-200 dark:bg-rose-950/50 dark:text-rose-300 dark:border-rose-800/70">
          <XCircle className="h-3.5 w-3.5" />
          Rejected
        </span>
      );
    }
    if (isDraft) {
      return (
        <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-medium bg-blue-50 text-blue-700 border border-blue-200 dark:bg-blue-950/50 dark:text-blue-300 dark:border-blue-800/70">
          <CheckCircle2 className="h-3.5 w-3.5" />
          Uploaded (Draft)
        </span>
      );
    }
    return (
      <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-medium bg-amber-50 text-amber-800 border border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800/70">
        <Clock className="h-3.5 w-3.5" />
        Pending Verification
      </span>
    );
  };

  // Lifecycle hero banner configuration
  const collegeName = application?.college?.name ?? 'your institution';
  const heroConfig = isFrozen
    ? {
        wrapper:
          'border-blue-200 dark:border-blue-800/60 bg-gradient-to-r from-blue-50/95 via-blue-50/60 to-indigo-50/80 dark:from-blue-950/45 dark:via-surface dark:to-indigo-950/30',
        iconBg: 'bg-blue-100 dark:bg-blue-900/60 text-primary',
        icon: <Hourglass className="h-6 w-6" />,
        titleColor: 'text-primary dark:text-blue-300',
        title: 'Under Review — Pending Verification',
        description: `Your application for ${collegeName} has been successfully submitted and is currently under review by the Acadlytic Super Admin team.`,
      }
    : isInitialDraft
    ? {
        wrapper:
          'border-blue-200/80 dark:border-blue-800/60 bg-gradient-to-r from-blue-50/90 via-surface to-indigo-50/60 dark:from-blue-950/40 dark:via-surface dark:to-indigo-950/25',
        iconBg: 'bg-blue-100 dark:bg-blue-900/60 text-primary',
        icon: <FileEdit className="h-6 w-6" />,
        titleColor: 'text-content-primary',
        title: 'Initial Application Draft — Not Yet Submitted',
        description: `Prepare your registration application for ${collegeName}. Complete institutional information and mandatory verification documents to submit for review.`,
      }
    : isCorrectionDraft
    ? {
        wrapper:
          'border-amber-200 dark:border-amber-800/60 bg-gradient-to-r from-amber-50/90 via-surface to-blue-50/50 dark:from-amber-950/35 dark:via-surface dark:to-blue-950/25',
        iconBg: 'bg-amber-100 dark:bg-amber-900/50 text-amber-600 dark:text-amber-400',
        icon: <FileEdit className="h-6 w-6" />,
        titleColor: 'text-content-primary',
        title: `Correction Draft — Revision v${currentRevision?.versionNumber}`,
        description: `Address the requested corrections for ${collegeName}, verify all updated documents, and submit the revised application for review.`,
      }
    : currentRevision?.status === 'ACTION_REQUIRED'
    ? {
        wrapper:
          'border-amber-200 dark:border-amber-800/60 bg-gradient-to-r from-amber-50/90 via-amber-50/50 to-surface dark:from-amber-950/40 dark:via-surface dark:to-surface',
        iconBg: 'bg-amber-100 dark:bg-amber-900/50 text-amber-600 dark:text-amber-400',
        icon: <AlertCircle className="h-6 w-6" />,
        titleColor: 'text-amber-900 dark:text-amber-300',
        title: 'Action Required — Corrections Requested',
        description: `The Super Admin team requested updates for ${collegeName}. Start a correction draft to apply the requested changes.`,
      }
    : {
        wrapper:
          'border-rose-200 dark:border-rose-800/60 bg-gradient-to-r from-rose-50/90 via-rose-50/50 to-surface dark:from-rose-950/40 dark:via-surface dark:to-surface',
        iconBg: 'bg-rose-100 dark:bg-rose-900/50 text-rose-600 dark:text-rose-400',
        icon: <XCircle className="h-6 w-6" />,
        titleColor: 'text-rose-900 dark:text-rose-300',
        title: 'Application Revision Rejected',
        description: `Revision v${currentRevision?.versionNumber} for ${collegeName} was rejected. Review the feedback below and start a correction draft if eligible.`,
      };

  return (
    <PageContainer maxWidth="7xl">
      <div className="space-y-6">
        {/* Breadcrumb & Unified Page Header */}
        <div className="space-y-3">
          <nav
            aria-label="Breadcrumb"
            className="flex items-center gap-1.5 text-xs text-content-secondary"
          >
            <Link
              to="/onboarding-status"
              className="inline-flex items-center gap-1 hover:text-content-primary transition-colors"
            >
              <Home className="h-3.5 w-3.5" />
              <span>Application</span>
            </Link>
            <ChevronRight className="h-3.5 w-3.5" />
            <span className="font-semibold text-primary">
              Application Status
            </span>
          </nav>

          <div className="flex items-start gap-3.5">
            <div className="h-11 w-11 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
              <FileText className="h-5 w-5" />
            </div>
            <div>
              <h1 className="text-xl sm:text-2xl font-bold tracking-tight text-content-primary">
                Institutional Onboarding Application
              </h1>
              <p className="text-sm text-content-secondary mt-0.5">
                Application for institutional registration and verification.
              </p>
            </div>
          </div>
        </div>

        {/* College Owner Email Verification Alert */}
        {!isEmailVerified && (
          <Alert
            variant="warning"
            title="Action Required: Verify Your College Owner Email Address"
          >
            <div className="space-y-3">
              <p>
                A verification link was sent to your College Owner email address ({user?.email}). You must verify your email address before submitting your application for Super Admin review.
              </p>
              <div className="pt-1">
                <ResendVerificationButton />
              </div>
            </div>
          </Alert>
        )}

        {actionError && (
          <Alert variant="error" title="Action Failed" className="text-xs">
            {actionError}
          </Alert>
        )}

        {isLoading && (
          <div className="py-24 flex flex-col items-center justify-center gap-3">
            <LoadingSpinner size="lg" />
            <p className="text-sm text-content-secondary font-medium">
              Loading institutional application...
            </p>
          </div>
        )}

        {!isLoading && (isError || !application) && (
          <ErrorState
            title="Unable to Load Application Status"
            message={
              isApiError(error)
                ? error.message
                : 'Failed to retrieve your application status. Please try again.'
            }
            onRetry={() => refetch()}
          />
        )}

        {!isLoading && application && currentRevision && (
          <div className="space-y-6">
            {/* Compact Lifecycle Status Hero Banner */}
            <div
              className={`rounded-2xl border p-5 sm:p-6 shadow-sm ${heroConfig.wrapper}`}
            >
              <div className="flex flex-col md:flex-row md:items-center md:justify-between gap-4">
                <div className="flex items-start gap-4">
                  <div
                    className={`h-12 w-12 rounded-2xl flex items-center justify-center shrink-0 ${heroConfig.iconBg}`}
                  >
                    {heroConfig.icon}
                  </div>
                  <div className="space-y-1">
                    <h2
                      className={`text-lg sm:text-xl font-bold tracking-tight ${heroConfig.titleColor}`}
                    >
                      {heroConfig.title}
                    </h2>
                    <p className="text-xs sm:text-sm text-content-secondary leading-relaxed max-w-2xl">
                      {heroConfig.description}
                    </p>
                  </div>
                </div>

                {/* Right-side Status Pill or Primary Lifecycle CTA */}
                <div className="flex flex-wrap items-center gap-3 shrink-0 self-start md:self-center">
                  {isFrozen ? (
                    <div className="inline-flex items-center gap-2.5 rounded-xl border border-line bg-surface px-4 py-2.5 shadow-xs">
                      <CheckCircle2 className="h-5 w-5 text-emerald-600 dark:text-emerald-400 shrink-0" />
                      <div className="text-xs">
                        <p className="font-semibold text-content-primary">Submitted</p>
                        <p className="text-content-secondary">
                          {formattedSubmittedAt || `Revision v${currentRevision.versionNumber}`}
                        </p>
                      </div>
                    </div>
                  ) : canStartCorrection ? (
                    <Button
                      type="button"
                      variant="primary"
                      size="sm"
                      onClick={handleStartCorrection}
                      isLoading={isStartingCorrection}
                    >
                      Start Correction Draft
                      <ArrowRight className="h-3.5 w-3.5 ml-1.5" />
                    </Button>
                  ) : (
                    <div className="inline-flex items-center gap-2.5 rounded-xl border border-line bg-surface px-4 py-2.5 shadow-xs text-xs">
                      <Clock className="h-4 w-4 text-primary shrink-0" />
                      <div>
                        <p className="font-semibold text-content-primary">
                          {isInitialDraft
                            ? 'Initial Draft'
                            : isCorrectionDraft
                            ? 'Correction Draft'
                            : currentRevision.status.replace('_', ' ')}
                        </p>
                        <p className="text-content-secondary">
                          Revision v{currentRevision.versionNumber}
                        </p>
                      </div>
                    </div>
                  )}
                </div>
              </div>
            </div>

            {/* Application Tabs */}
            <div
              role="tablist"
              aria-label="Application sections"
              className="border-b border-line flex items-center gap-6"
            >
              <button
                type="button"
                role="tab"
                aria-selected={activeTab === 'overview'}
                onClick={() => setActiveTab('overview')}
                className={`inline-flex items-center gap-2 pb-3 text-sm font-semibold border-b-2 transition-colors ${
                  activeTab === 'overview'
                    ? 'border-primary text-primary'
                    : 'border-transparent text-content-secondary hover:text-content-primary'
                }`}
              >
                <LayoutGrid className="h-4 w-4" />
                <span>Application Overview</span>
              </button>

              <button
                type="button"
                role="tab"
                aria-selected={activeTab === 'history'}
                onClick={() => setActiveTab('history')}
                className={`inline-flex items-center gap-2 pb-3 text-sm font-semibold border-b-2 transition-colors ${
                  activeTab === 'history'
                    ? 'border-primary text-primary'
                    : 'border-transparent text-content-secondary hover:text-content-primary'
                }`}
              >
                <History className="h-4 w-4" />
                <span>Submission History ({submittedRevisions.length})</span>
              </button>
            </div>

            {activeTab === 'overview' ? (
              <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
                {/* Left / Main Column */}
                <div className="lg:col-span-8 space-y-6">
                  {/* Review Feedback when applicable */}
                  <ReviewFeedbackCard
                    feedback={application.reviewFeedback}
                    status={currentRevision.status}
                  />

                  {/* Application Summary */}
                  <div className="rounded-2xl border border-line bg-surface p-5 sm:p-6 shadow-sm space-y-4">
                    <div className="flex flex-wrap items-center justify-between gap-2 pb-3 border-b border-line">
                      <div className="flex items-center gap-2">
                        <FileText className="h-4 w-4 text-primary" />
                        <h3 className="text-base font-semibold text-content-primary">
                          Application Summary
                        </h3>
                      </div>
                      {isFrozen ? (
                        <span className="inline-flex items-center gap-1.5 rounded-full border border-blue-200 dark:border-blue-800/60 bg-blue-50 dark:bg-blue-950/50 px-3 py-1 text-xs font-medium text-blue-700 dark:text-blue-300">
                          <Lock className="h-3 w-3" />
                          Read-Only (Under Review)
                        </span>
                      ) : (
                        <span className="inline-flex items-center gap-1.5 rounded-full border border-line bg-subtle px-3 py-1 text-xs font-medium text-content-primary">
                          <FileEdit className="h-3 w-3 text-primary" />
                          {isDraft ? 'Editable Draft' : currentRevision.status.replace('_', ' ')}
                        </span>
                      )}
                    </div>

                    <dl className="grid grid-cols-2 sm:grid-cols-4 gap-4 text-xs">
                      <div>
                        <dt className="text-content-secondary">Revision Reference</dt>
                        <dd className="font-semibold text-content-primary mt-1 font-mono">
                          v{currentRevision.versionNumber} (#{currentRevision.id})
                        </dd>
                      </div>
                      <div>
                        <dt className="text-content-secondary">Current Status</dt>
                        <dd className="mt-1">
                          {isFrozen ? (
                            <span className="inline-flex items-center gap-1 rounded-full bg-amber-50 dark:bg-amber-950/50 border border-amber-200 dark:border-amber-800/70 px-2.5 py-0.5 text-xs font-medium text-amber-800 dark:text-amber-300">
                              <Hourglass className="h-3 w-3" />
                              Pending Verification
                            </span>
                          ) : (
                            <span className="inline-flex items-center gap-1 rounded-full bg-blue-50 dark:bg-blue-950/50 border border-blue-200 dark:border-blue-800/70 px-2.5 py-0.5 text-xs font-medium text-blue-700 dark:text-blue-300">
                              {isInitialDraft
                                ? 'Initial Draft'
                                : isCorrectionDraft
                                ? 'Correction Draft'
                                : currentRevision.status.replace('_', ' ')}
                            </span>
                          )}
                        </dd>
                      </div>
                      <div>
                        <dt className="text-content-secondary">
                          {formattedSubmittedAt ? 'Submitted On' : 'Submission State'}
                        </dt>
                        <dd className="font-semibold text-content-primary mt-1">
                          {formattedSubmittedAt || 'Not yet submitted'}
                        </dd>
                      </div>
                      <div>
                        <dt className="text-content-secondary">Current Stage</dt>
                        <dd className="font-semibold text-content-primary mt-1">
                          {isFrozen
                            ? 'Under Review'
                            : currentRevision.status === 'ACTION_REQUIRED'
                            ? 'Corrections Required'
                            : currentRevision.status === 'REJECTED'
                            ? 'Rejected'
                            : 'Draft Preparation'}
                        </dd>
                      </div>
                    </dl>
                  </div>

                  {/* Institutional Profile & Contact Details (2-Column) */}
                  <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
                    <div className="rounded-2xl border border-line bg-surface p-5 shadow-sm space-y-3">
                      <div className="flex items-center justify-between gap-2 pb-2.5 border-b border-line">
                        <div className="flex items-center gap-2">
                          <Building2 className="h-4 w-4 text-primary" />
                          <h3 className="text-sm font-semibold text-content-primary">
                            Institutional Profile
                          </h3>
                        </div>
                        {isDraft && !isFrozen && (
                          <button
                            type="button"
                            onClick={() => navigate('/onboarding-status/institution')}
                            className="inline-flex items-center gap-1 text-xs font-semibold text-primary hover:underline"
                          >
                            <Pencil className="h-3 w-3" />
                            Manage
                          </button>
                        )}
                      </div>
                      <dl className="divide-y divide-line text-xs">
                        <div className="py-2 grid grid-cols-12 gap-2">
                          <dt className="col-span-5 text-content-secondary">College Name</dt>
                          <dd className="col-span-7 font-medium text-content-primary break-words">
                            {currentRevision.profile.legalName || application.college.name}
                          </dd>
                        </div>
                        <div className="py-2 grid grid-cols-12 gap-2 items-center">
                          <dt className="col-span-5 text-content-secondary">College Code</dt>
                          <dd className="col-span-7">
                            <span className="font-mono font-semibold text-content-primary bg-subtle px-2 py-0.5 rounded border border-line">
                              {application.college.code}
                            </span>
                          </dd>
                        </div>
                        <div className="py-2 grid grid-cols-12 gap-2">
                          <dt className="col-span-5 text-content-secondary">Affiliated University</dt>
                          <dd className="col-span-7 font-medium text-content-primary break-words">
                            {currentRevision.profile.affiliatedUniversityName || 'Not specified'}
                          </dd>
                        </div>
                        <div className="py-2 grid grid-cols-12 gap-2">
                          <dt className="col-span-5 text-content-secondary">Approval Status</dt>
                          <dd className="col-span-7 font-medium text-content-primary">
                            {application.college.approvalStatus}
                          </dd>
                        </div>
                      </dl>
                    </div>

                    <div className="rounded-2xl border border-line bg-surface p-5 shadow-sm space-y-3">
                      <div className="flex items-center justify-between gap-2 pb-2.5 border-b border-line">
                        <div className="flex items-center gap-2">
                          <MapPin className="h-4 w-4 text-primary" />
                          <h3 className="text-sm font-semibold text-content-primary">
                            Contact &amp; Address Details
                          </h3>
                        </div>
                      </div>
                      <dl className="divide-y divide-line text-xs">
                        <div className="py-2 grid grid-cols-12 gap-2">
                          <dt className="col-span-5 text-content-secondary">Address</dt>
                          <dd className="col-span-7 font-medium text-content-primary break-words">
                            {[
                              currentRevision.profile.addressLine1,
                              currentRevision.profile.addressLine2,
                            ]
                              .filter(Boolean)
                              .join(', ') || 'Not specified'}
                          </dd>
                        </div>
                        <div className="py-2 grid grid-cols-12 gap-2">
                          <dt className="col-span-5 text-content-secondary">City / State</dt>
                          <dd className="col-span-7 font-medium text-content-primary">
                            {[
                              currentRevision.profile.city,
                              currentRevision.profile.state,
                            ]
                              .filter(Boolean)
                              .join(', ') || 'Not specified'}
                          </dd>
                        </div>
                        <div className="py-2 grid grid-cols-12 gap-2">
                          <dt className="col-span-5 text-content-secondary">Postal / Country</dt>
                          <dd className="col-span-7 font-medium text-content-primary">
                            {[
                              currentRevision.profile.postalCode,
                              currentRevision.profile.country,
                            ]
                              .filter(Boolean)
                              .join(', ') || 'Not specified'}
                          </dd>
                        </div>
                        <div className="py-2 grid grid-cols-12 gap-2">
                          <dt className="col-span-5 text-content-secondary">Contact Phone</dt>
                          <dd className="col-span-7 font-medium text-content-primary">
                            {currentRevision.profile.contactPhone || 'Not specified'}
                          </dd>
                        </div>
                        <div className="py-2 grid grid-cols-12 gap-2">
                          <dt className="col-span-5 text-content-secondary">Website</dt>
                          <dd className="col-span-7 font-medium break-all">
                            {currentRevision.profile.websiteUrl ? (
                              <a
                                href={currentRevision.profile.websiteUrl}
                                target="_blank"
                                rel="noreferrer noopener"
                                className="text-primary hover:underline"
                              >
                                {currentRevision.profile.websiteUrl}
                              </a>
                            ) : (
                              <span className="text-content-secondary">Not specified</span>
                            )}
                          </dd>
                        </div>
                      </dl>
                    </div>
                  </div>

                  {/* Compact Verification Documents Summary Table */}
                  <div className="rounded-2xl border border-line bg-surface p-5 sm:p-6 shadow-sm space-y-4">
                    <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-3 border-b border-line">
                      <div className="flex items-center gap-2">
                        <FileCheck2 className="h-4 w-4 text-primary" />
                        <h3 className="text-base font-semibold text-content-primary">
                          Verification Documents
                        </h3>
                      </div>

                      <div className="flex flex-wrap items-center gap-3 text-xs">
                        <span className="text-content-secondary">
                          Required Documents Uploaded:{' '}
                          <span className="font-semibold text-content-primary">
                            {uploadedRequiredCount} of {requiredCategories.length}
                          </span>
                        </span>
                        <div className="w-20 h-2 rounded-full bg-subtle overflow-hidden">
                          <div
                            className="h-full rounded-full bg-primary"
                            style={{ width: `${docProgressPercent}%` }}
                          />
                        </div>
                        <span className="font-semibold text-content-primary">
                          {docProgressPercent}% uploaded
                        </span>
                        {isDraft && !isFrozen && (
                          <Button
                            type="button"
                            variant="outline"
                            size="sm"
                            onClick={() => navigate('/onboarding-status/documents')}
                          >
                            Manage Documents
                          </Button>
                        )}
                      </div>
                    </div>

                    <div className="overflow-x-auto">
                      <table className="w-full text-left border-collapse text-xs">
                        <thead>
                          <tr className="border-b border-line text-content-secondary">
                            <th className="py-2.5 pr-3 font-semibold">Document Category</th>
                            <th className="py-2.5 px-3 font-semibold">Requirement</th>
                            <th className="py-2.5 px-3 font-semibold">Uploaded Document</th>
                            <th className="py-2.5 pl-3 font-semibold text-right">
                              Status
                            </th>
                          </tr>
                        </thead>
                        <tbody className="divide-y divide-line">
                          {visibleDocumentRows.map((spec) => {
                            const matchingDocs = application.activeDocuments.filter(
                              (d) => d.documentCategory === spec.category
                            );
                            const primaryDoc = matchingDocs[0];

                            return (
                              <tr key={spec.category} className="align-middle">
                                <td className="py-3 pr-3 font-medium text-content-primary">
                                  {spec.label}
                                </td>
                                <td className="py-3 px-3">
                                  <span
                                    className={`inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-semibold border ${
                                      spec.isMandatory
                                        ? 'bg-rose-50 text-rose-700 border-rose-200 dark:bg-rose-950/50 dark:text-rose-300 dark:border-rose-800/70'
                                        : 'bg-blue-50 text-blue-700 border-blue-200 dark:bg-blue-950/50 dark:text-blue-300 dark:border-blue-800/70'
                                    }`}
                                  >
                                    {spec.isMandatory ? 'Mandatory' : 'Conditional'}
                                  </span>
                                </td>
                                <td className="py-3 px-3">
                                  {matchingDocs.length > 0 ? (
                                    <div className="space-y-1.5">
                                      {matchingDocs.map((doc) => (
                                        <div
                                          key={doc.id}
                                          className="flex flex-wrap items-center gap-2"
                                        >
                                          <button
                                            type="button"
                                            onClick={() => handlePreview(doc)}
                                            className="font-medium text-primary hover:underline break-all text-left"
                                            title="Preview document"
                                          >
                                            {doc.originalFilename}
                                          </button>
                                          <span className="text-content-secondary">
                                            ({formatBytes(doc.fileSizeBytes)})
                                          </span>
                                          <button
                                            type="button"
                                            onClick={() => handlePreview(doc)}
                                            className="text-content-secondary hover:text-primary"
                                            title="Preview"
                                          >
                                            <Eye className="h-3.5 w-3.5" />
                                          </button>
                                          <button
                                            type="button"
                                            onClick={() => handleDownload(doc)}
                                            disabled={downloadingId === doc.id}
                                            className="text-content-secondary hover:text-primary"
                                            title="Download"
                                          >
                                            <Download className="h-3.5 w-3.5" />
                                          </button>
                                        </div>
                                      ))}
                                      {primaryDoc?.rejectionReason && (
                                        <p className="text-[11px] text-rose-600 dark:text-rose-400">
                                          Reason: {primaryDoc.rejectionReason}
                                        </p>
                                      )}
                                    </div>
                                  ) : (
                                    <span className="text-content-secondary">
                                      — Not Uploaded —
                                    </span>
                                  )}
                                </td>
                                <td className="py-3 pl-3 text-right">
                                  {renderDocStatusBadge(spec, primaryDoc)}
                                </td>
                              </tr>
                            );
                          })}
                        </tbody>
                      </table>
                    </div>
                  </div>
                </div>

                {/* Right Column: Contextual Readiness / Timeline + What Happens Next */}
                <div className="lg:col-span-4 space-y-6">
                  {/* Submission Readiness Card (Draft states) */}
                  {isDraft && !isFrozen && (
                    <div className="rounded-2xl border border-line bg-surface p-5 shadow-sm space-y-4">
                      <div className="flex items-center gap-2 pb-2.5 border-b border-line">
                        <ClipboardCheck className="h-4 w-4 text-primary" />
                        <h3 className="text-sm font-semibold text-content-primary">
                          Submission Readiness
                        </h3>
                      </div>

                      <div className="space-y-2.5 text-xs">
                        <div className="flex items-center justify-between gap-2">
                          <span className="flex items-center gap-2 text-content-primary font-medium">
                            {isEmailVerified ? (
                              <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400 shrink-0" />
                            ) : (
                              <AlertCircle className="h-4 w-4 text-amber-600 dark:text-amber-400 shrink-0" />
                            )}
                            <span>College Owner Email Verification</span>
                          </span>
                          <span
                            className={`font-semibold shrink-0 ${
                              isEmailVerified
                                ? 'text-emerald-600 dark:text-emerald-400'
                                : 'text-amber-600 dark:text-amber-400'
                            }`}
                          >
                            {isEmailVerified ? 'Verified' : 'Required'}
                          </span>
                        </div>

                        <div className="flex items-center justify-between gap-2">
                          <span className="flex items-center gap-2 text-content-primary font-medium">
                            {hasProfileCompleted ? (
                              <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400 shrink-0" />
                            ) : (
                              <Clock className="h-4 w-4 text-amber-600 dark:text-amber-400 shrink-0" />
                            )}
                            <span>Institutional Information</span>
                          </span>
                          <button
                            type="button"
                            onClick={() => navigate('/onboarding-status/institution')}
                            className="font-semibold text-primary hover:underline shrink-0"
                          >
                            {hasProfileCompleted ? 'Completed' : 'Edit'}
                          </button>
                        </div>

                        <div className="flex items-center justify-between gap-2">
                          <span className="flex items-center gap-2 text-content-primary font-medium">
                            {mandatoryDocsCount >= 2 ? (
                              <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400 shrink-0" />
                            ) : (
                              <Clock className="h-4 w-4 text-amber-600 dark:text-amber-400 shrink-0" />
                            )}
                            <span>
                              Mandatory Documents ({Math.min(mandatoryDocsCount, 2)}/2)
                            </span>
                          </span>
                          <button
                            type="button"
                            onClick={() => navigate('/onboarding-status/documents')}
                            className="font-semibold text-primary hover:underline shrink-0"
                          >
                            {mandatoryDocsCount >= 2 ? 'Completed' : 'Upload'}
                          </button>
                        </div>

                        {isCorrectionDraft && (application?.checklist?.openCorrectionCount ?? 0) > 0 && (() => {
                          const totalCorr = application.checklist.openCorrectionCount ?? 0;
                          const addressedCorr = application.checklist.addressedCorrectionCount ?? 0;
                          const allAddressed = addressedCorr >= totalCorr;
                          return (
                            <div className="flex items-center justify-between gap-2">
                              <span className="flex items-center gap-2 text-content-primary font-medium">
                                {allAddressed ? (
                                  <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400 shrink-0" />
                                ) : (
                                  <AlertCircle className="h-4 w-4 text-amber-600 dark:text-amber-400 shrink-0" />
                                )}
                                <span>
                                  Required Corrections ({addressedCorr}/{totalCorr})
                                </span>
                              </span>
                              <button
                                type="button"
                                onClick={() => navigate('/onboarding-status/corrections')}
                                className="font-semibold text-primary hover:underline shrink-0"
                              >
                                {allAddressed ? 'View' : 'Resolve'}
                              </button>
                            </div>
                          );
                        })()}
                      </div>

                      <div className="pt-2 border-t border-line space-y-2">
                        <Button
                          type="button"
                          variant="primary"
                          className="w-full"
                          onClick={() => setIsSubmitModalOpen(true)}
                          disabled={!canSubmit || isSubmittingApplication}
                          isLoading={isSubmittingApplication}
                        >
                          <Send className="h-4 w-4 mr-1.5" />
                          {isCorrectionDraft
                            ? 'Submit Revised Application'
                            : 'Review & Submit Application'}
                        </Button>
                        {!canSubmit && (
                          <div className="space-y-1.5 text-center">
                            <p className="text-[11px] text-content-secondary">
                              {isCorrectionDraft &&
                              (application?.checklist?.openCorrectionCount ?? 0) >
                                (application?.checklist?.addressedCorrectionCount ?? 0)
                                ? `Address all required corrections (${application?.checklist?.addressedCorrectionCount ?? 0}/${application?.checklist?.openCorrectionCount ?? 0}) to enable resubmission.`
                                : 'Complete all required items above to enable submission.'}
                            </p>
                            {isCorrectionDraft && (
                              <Button
                                type="button"
                                variant="outline"
                                size="sm"
                                className="w-full text-xs"
                                onClick={() => navigate('/onboarding-status/corrections')}
                              >
                                View Required Corrections
                              </Button>
                            )}
                          </div>
                        )}
                      </div>
                    </div>
                  )}

                  {/* Submission Timeline */}
                  <div className="rounded-2xl border border-line bg-surface p-5 shadow-sm space-y-4">
                    <div className="flex items-center justify-between gap-2 pb-2.5 border-b border-line">
                      <div className="flex items-center gap-2">
                        <History className="h-4 w-4 text-primary" />
                        <h3 className="text-sm font-semibold text-content-primary">
                          Submission Timeline
                        </h3>
                      </div>
                      {submittedRevisions.length > 0 && (
                        <button
                          type="button"
                          onClick={() => setActiveTab('history')}
                          className="text-xs font-semibold text-primary hover:underline"
                        >
                          View All
                        </button>
                      )}
                    </div>

                    {submittedRevisions.length === 0 ? (
                      <div className="rounded-xl border border-dashed border-line bg-subtle/40 p-4 text-center space-y-1.5">
                        <Clock className="h-5 w-5 text-content-secondary mx-auto" />
                        <p className="text-xs font-semibold text-content-primary">
                          No Submissions Yet
                        </p>
                        <p className="text-[11px] text-content-secondary leading-relaxed">
                          Your submission timeline will appear here once you submit Revision v{currentRevision.versionNumber} for verification.
                        </p>
                      </div>
                    ) : (
                      <div className="relative space-y-4 pl-1">
                        {submittedRevisions.slice(0, 4).map((rev, idx) => (
                          <div key={rev.id} className="relative flex items-start gap-3 text-xs">
                            {(idx < Math.min(submittedRevisions.length, 4) - 1 || isFrozen) && (
                              <span
                                aria-hidden="true"
                                className="absolute left-[9px] top-6 bottom-[-16px] w-px bg-line"
                              />
                            )}
                            <CheckCircle2 className="h-5 w-5 text-emerald-600 dark:text-emerald-400 shrink-0 bg-surface" />
                            <div className="min-w-0 flex-1">
                              <p className="font-semibold text-content-primary">
                                Revision v{rev.versionNumber} — {rev.status.replace('_', ' ')}
                              </p>
                              <p className="text-content-secondary mt-0.5">
                                {rev.submittedForReviewAt
                                  ? new Date(rev.submittedForReviewAt).toLocaleString()
                                  : ''}
                              </p>
                            </div>
                          </div>
                        ))}

                        {isFrozen && (
                          <div className="relative flex items-start gap-3 text-xs">
                            <span className="h-5 w-5 rounded-full border-2 border-primary bg-blue-50 dark:bg-blue-950/60 flex items-center justify-center shrink-0">
                              <span className="h-2 w-2 rounded-full bg-primary" />
                            </span>
                            <div className="min-w-0 flex-1">
                              <p className="font-semibold text-primary">Review in Progress</p>
                              <p className="text-content-secondary mt-0.5">
                                Currently under verification by the Acadlytic Super Admin team.
                              </p>
                            </div>
                          </div>
                        )}
                      </div>
                    )}
                  </div>

                  {/* What Happens Next? */}
                  <div className="rounded-2xl border border-line bg-surface p-5 shadow-sm space-y-3">
                    <div className="flex items-center gap-2 pb-2.5 border-b border-line">
                      <Info className="h-4 w-4 text-primary" />
                      <h3 className="text-sm font-semibold text-content-primary">
                        What Happens Next?
                      </h3>
                    </div>
                    {isFrozen ? (
                      <ul className="space-y-3 text-xs text-content-secondary">
                        <li className="flex items-start gap-2.5">
                          <Clock className="h-4 w-4 text-primary shrink-0 mt-0.5" />
                          <span>
                            Our team is reviewing your institutional information and submitted verification documents.
                          </span>
                        </li>
                        <li className="flex items-start gap-2.5">
                          <Lock className="h-4 w-4 text-primary shrink-0 mt-0.5" />
                          <span>
                            Submitted information and documents remain read-only while the application is under review.
                          </span>
                        </li>
                        <li className="flex items-start gap-2.5">
                          <FileEdit className="h-4 w-4 text-primary shrink-0 mt-0.5" />
                          <span>
                            If corrections or additional documents are required, you will receive structured instructions.
                          </span>
                        </li>
                        <li className="flex items-start gap-2.5">
                          <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400 shrink-0 mt-0.5" />
                          <span>
                            Once verified and approved, your full College Owner workspace unlocks automatically.
                          </span>
                        </li>
                      </ul>
                    ) : (
                      <ul className="space-y-3 text-xs text-content-secondary">
                        <li className="flex items-start gap-2.5">
                          <Building2 className="h-4 w-4 text-primary shrink-0 mt-0.5" />
                          <span>
                            Confirm your institutional profile, address, and contact details are accurate.
                          </span>
                        </li>
                        <li className="flex items-start gap-2.5">
                          <FileCheck2 className="h-4 w-4 text-primary shrink-0 mt-0.5" />
                          <span>
                            Upload the two mandatory baseline verification documents (and any requested conditional documents).
                          </span>
                        </li>
                        <li className="flex items-start gap-2.5">
                          <Lock className="h-4 w-4 text-primary shrink-0 mt-0.5" />
                          <span>
                            Once submitted, your application locks in read-only mode for Super Admin verification.
                          </span>
                        </li>
                        <li className="flex items-start gap-2.5">
                          <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400 shrink-0 mt-0.5" />
                          <span>
                            After approval, your College Owner dashboard and management tools unlock automatically.
                          </span>
                        </li>
                      </ul>
                    )}
                  </div>
                </div>
              </div>
            ) : (
              /* Submission History Tab */
              <div className="space-y-6">
                <ReviewFeedbackCard
                  feedback={application.reviewFeedback}
                  status={currentRevision.status}
                />

                <div className="rounded-2xl border border-line bg-surface p-5 sm:p-6 shadow-sm space-y-4">
                  <div className="flex items-center justify-between gap-2 pb-3 border-b border-line">
                    <div className="flex items-center gap-2">
                      <History className="h-4 w-4 text-primary" />
                      <h3 className="text-base font-semibold text-content-primary">
                        Submission &amp; Revision History
                      </h3>
                    </div>
                    {submittedRevisions.length > 0 && (
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        onClick={() => setIsHistoryDrawerOpen(true)}
                      >
                        Open Detailed Drawer
                      </Button>
                    )}
                  </div>

                  {submittedRevisions.length === 0 ? (
                    <div className="rounded-xl border border-dashed border-line bg-subtle/40 py-12 px-6 text-center space-y-2.5">
                      <div className="h-11 w-11 rounded-full bg-blue-50 dark:bg-blue-950/50 text-primary flex items-center justify-center mx-auto">
                        <History className="h-5 w-5" />
                      </div>
                      <h4 className="text-sm font-semibold text-content-primary">
                        No Submissions Recorded Yet
                      </h4>
                      <p className="text-xs text-content-secondary max-w-md mx-auto leading-relaxed">
                        Your initial application draft (Revision v{currentRevision.versionNumber}) has not been submitted for review yet. Once submitted, every revision and review decision will appear here.
                      </p>
                    </div>
                  ) : (
                    <div className="space-y-3">
                      {submittedRevisions.map((rev) => (
                        <div
                          key={rev.id}
                          className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 rounded-xl border border-line bg-subtle/40 p-4 text-xs"
                        >
                          <div className="space-y-0.5">
                            <p className="font-semibold text-content-primary">
                              Revision v{rev.versionNumber} — {rev.status.replace('_', ' ')}
                            </p>
                            <p className="text-content-secondary">
                              {rev.submittedForReviewAt
                                ? `Submitted on ${new Date(rev.submittedForReviewAt).toLocaleString()}`
                                : ''}
                            </p>
                          </div>
                          {rev.reviewedAt && (
                            <span className="text-content-secondary shrink-0">
                              Reviewed on {new Date(rev.reviewedAt).toLocaleString()}
                            </span>
                          )}
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              </div>
            )}

            {/* Submit Application Modal (only rendered when draft is editable) */}
            {isDraft && !isFrozen && (
              <SubmitApplicationModal
                isOpen={isSubmitModalOpen}
                onClose={() => setIsSubmitModalOpen(false)}
                onSubmit={handleConfirmSubmit}
                isSubmitting={isSubmittingApplication}
                versionNumber={currentRevision.versionNumber}
                checklist={application.checklist}
                error={actionError}
              />
            )}

            {/* Revision History Drawer */}
            <RevisionHistoryDrawer
              isOpen={isHistoryDrawerOpen}
              onClose={() => setIsHistoryDrawerOpen(false)}
              revisionHistory={application.revisionHistory}
            />

            {/* Read-Only Document Preview Modal */}
            <Modal
              isOpen={Boolean(previewDoc)}
              onClose={handleClosePreview}
              title={previewDoc?.originalFilename || 'Document Preview'}
              description={
                previewDoc
                  ? `${DOCUMENT_CATEGORY_LABELS[previewDoc.documentCategory]} · ${formatBytes(
                      previewDoc.fileSizeBytes
                    )}`
                  : undefined
              }
              size="xl"
            >
              <div className="space-y-4">
                {isLoadingPreview && (
                  <div className="py-16 flex flex-col items-center justify-center gap-3">
                    <LoadingSpinner size="lg" />
                    <p className="text-xs text-content-secondary">
                      Loading secure document preview...
                    </p>
                  </div>
                )}

                {previewError && (
                  <div className="rounded-xl border border-rose-200 dark:border-rose-800/60 bg-rose-50 dark:bg-rose-950/30 p-4 text-xs text-rose-800 dark:text-rose-200">
                    {previewError}
                  </div>
                )}

                {!isLoadingPreview && !previewError && previewUrl && (
                  <div className="rounded-xl border border-line bg-subtle/40 overflow-hidden">
                    {previewMime.toLowerCase().includes('pdf') ? (
                      <iframe
                        src={previewUrl}
                        title={previewDoc?.originalFilename || 'PDF Preview'}
                        className="w-full h-[65vh] bg-white"
                      />
                    ) : (
                      <div className="p-4 flex justify-center max-h-[65vh] overflow-auto">
                        <img
                          src={previewUrl}
                          alt={previewDoc?.originalFilename || 'Document preview'}
                          className="max-w-full max-h-[60vh] object-contain rounded"
                        />
                      </div>
                    )}
                  </div>
                )}

                <div className="flex justify-end gap-2 pt-2 border-t border-line">
                  {previewDoc && (
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      onClick={() => handleDownload(previewDoc)}
                    >
                      <Download className="h-3.5 w-3.5 mr-1.5" />
                      Download
                    </Button>
                  )}
                  <Button
                    type="button"
                    variant="primary"
                    size="sm"
                    onClick={handleClosePreview}
                  >
                    Close
                  </Button>
                </div>
              </div>
            </Modal>
          </div>
        )}
      </div>
    </PageContainer>
  );
};
