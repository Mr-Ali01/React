import React, { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useQueryClient } from '@tanstack/react-query';
import {
  AlertCircle,
  ArrowLeft,
  ArrowRight,
  Ban,
  Building2,
  Calendar,
  CheckCircle2,
  ChevronRight,
  Circle,
  ClipboardCheck,
  Clock,
  Download,
  FileCheck2,
  FileEdit,
  FileText,
  History,
  Home,
  Info,
  Lock,
  RefreshCw,
  Send,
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
  CollegeProfileCard,
  DOCUMENT_CATEGORY_LABELS,
  DocumentUploadModal,
  EditProfileModal,
  formatBytes,
  ReviewFeedbackCard,
  RevisionHistoryDrawer,
  StructuredCorrectionTasksCard,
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
  useUpdateDraftProfile,
} from '@/hooks/useOnboarding';
import {
  CorrectionRequestDto,
  DocumentCategory,
  DocumentResponse,
} from '@/types';
import { computeDocumentRequirements } from '@/utils/documentRequirements';
import { isApiError } from '@/services/api';

export const RequiredCorrectionsPage: React.FC = () => {
  const { user } = useAuthStore();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const [activeTab, setActiveTab] = useState<'tasks' | 'summary' | 'history'>(
    'tasks'
  );
  const [correctionExplanations, setCorrectionExplanations] = useState<
    Record<number, string>
  >({});
  const [isEditProfileOpen, setIsEditProfileOpen] = useState(false);
  const [isUploadModalOpen, setIsUploadModalOpen] = useState(false);
  const [uploadCategory, setUploadCategory] = useState<DocumentCategory | null>(
    null
  );
  const [replacingDoc, setReplacingDoc] = useState<DocumentResponse | null>(
    null
  );
  const [replacingDocumentId, setReplacingDocumentId] = useState<number | null>(
    null
  );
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

  const { mutate: saveDraftProfile, isPending: isSavingExplanations } =
    useUpdateDraftProfile();
  const [explanationsSavedNotice, setExplanationsSavedNotice] = useState(false);

  // Hydrate persisted explanations from server on load/refresh (BD-R1-04 / IG-R1-03)
  useEffect(() => {
    const items = application?.correctionRequests ?? [];
    if (items.length === 0) return;
    setCorrectionExplanations((prev) => {
      const next = { ...prev };
      let changed = false;
      items.forEach((item) => {
        if (
          item.applicantExplanation &&
          next[item.id] === undefined
        ) {
          next[item.id] = item.applicantExplanation;
          changed = true;
        }
      });
      return changed ? next : prev;
    });
  }, [application?.correctionRequests]);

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

  const handleOpenUpload = (
    category?: DocumentCategory,
    replaceDoc?: DocumentResponse,
    replacesDocId?: number
  ) => {
    setActionError(null);
    setReplacingDoc(replaceDoc || null);
    setReplacingDocumentId(replaceDoc?.id ?? replacesDocId ?? null);
    setUploadCategory(category || replaceDoc?.documentCategory || null);
    setIsUploadModalOpen(true);
  };

  const handleCloseUpload = () => {
    setIsUploadModalOpen(false);
    setReplacingDoc(null);
    setReplacingDocumentId(null);
    setUploadCategory(null);
  };

  const handleConfirmSubmit = () => {
    setActionError(null);
    const hasExplanations = Object.values(correctionExplanations).some(
      (v) => v.trim().length > 0
    );
    submitApplication(
      {
        expectedDraftVersion: currentRevision?.draftVersion ?? 0,
        ...(hasExplanations ? { correctionExplanations } : {}),
      },
      {
        onSuccess: () => {
          setIsSubmitModalOpen(false);
          navigate('/onboarding-status/application-status');
        },
        onError: (err: unknown) => {
          setActionError(
            isApiError(err)
              ? err.message || 'Failed to submit application.'
              : 'An unexpected error occurred. Please try again.'
          );
        },
      }
    );
  };

  const handlePreview = async (doc: DocumentResponse) => {
    setPreviewDoc(doc);
    setIsLoadingPreview(true);
    setPreviewError(null);
    try {
      const { url, mimeType } = await onboardingService.getDocumentPreviewUrl(
        doc.id
      );
      setPreviewUrl(url);
      setPreviewMime(mimeType || doc.mimeType);
    } catch {
      setPreviewError(
        'Unable to load document preview. Please try downloading instead.'
      );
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
    await onboardingService.downloadDocument(doc.id, doc.originalFilename);
  };

  const currentRevision = application?.currentRevision;
  const isDraft = isDraftEditable(currentRevision);
  const isFrozen = isApplicationFrozenInReview(
    currentRevision,
    application?.checklist
  );
  const isEditable = isDraft && !isFrozen;

  const correctionRequests: CorrectionRequestDto[] =
    application?.correctionRequests ?? [];

  const docReqs = computeDocumentRequirements(
    application?.activeDocuments ?? [],
    correctionRequests,
    application?.checklist
  );

  const infoIssues = correctionRequests.filter(
    (c) => c.targetType === 'INFO_ISSUE'
  );
  const docIssues = correctionRequests.filter(
    (c) => c.targetType === 'DOCUMENT_ISSUE'
  );
  const additionalDocs = correctionRequests.filter(
    (c) => c.targetType === 'ADDITIONAL_DOCUMENT'
  );

  const isAddressed = (c: CorrectionRequestDto) =>
    Boolean(c.draftAddressed) ||
    c.resolutionStatus === 'ACCEPTED' ||
    c.resolutionStatus === 'PENDING_REVIEW';

  const infoAddressedCount = infoIssues.filter(isAddressed).length;
  const docAddressedCount = docIssues.filter(isAddressed).length;
  const addAddressedCount = additionalDocs.filter(isAddressed).length;

  const totalTasksCount = correctionRequests.length;
  const addressedTasksCount = correctionRequests.filter(isAddressed).length;
  const progressPercent =
    totalTasksCount > 0
      ? Math.round((addressedTasksCount / totalTasksCount) * 100)
      : 0;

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

  const hasHistoricalFeedback = Boolean(
    application?.reviewFeedback?.reviewNotes ||
      application?.reviewFeedback?.rejectionReason ||
      currentRevision?.status === 'ACTION_REQUIRED' ||
      currentRevision?.status === 'REJECTED'
  );

  const submittedRevisions =
    application?.revisionHistory.filter((rev) =>
      Boolean(rev.submittedForReviewAt)
    ) ?? [];

  const requestedAtFormatted = application?.reviewFeedback?.reviewedAt
    ? new Date(application.reviewFeedback.reviewedAt).toLocaleString(
        undefined,
        {
          day: '2-digit',
          month: 'short',
          year: 'numeric',
          hour: 'numeric',
          minute: '2-digit',
        }
      )
    : 'Not recorded';

  return (
    <PageContainer maxWidth="7xl">
      <div className="space-y-6">
        {/* Breadcrumb & Page Header */}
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
              Required Corrections
            </span>
          </nav>

          <div className="flex items-start gap-3.5">
            <div className="h-11 w-11 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
              <FileEdit className="h-5 w-5" />
            </div>
            <div>
              <h1 className="text-xl sm:text-2xl font-bold tracking-tight text-content-primary">
                Required Corrections
              </h1>
              <p className="text-sm text-content-secondary mt-0.5">
                Please review the issues identified by the Acadlytic review team, make the required updates and resubmit your application.
              </p>
            </div>
          </div>
        </div>

        {/* Email Verification Alert */}
        {!isEmailVerified && (
          <Alert
            variant="warning"
            title="Action Required: Verify Your College Owner Email Address"
          >
            <div className="space-y-3">
              <p>
                A verification link was sent to your College Owner email address ({user?.email}). You must verify your email address before uploading documents or resubmitting your application.
              </p>
              <div className="pt-1">
                <ResendVerificationButton />
              </div>
            </div>
          </Alert>
        )}

        {/* Read-Only Under Review Notice */}
        {isFrozen && (
          <div className="rounded-xl border border-sky-200 dark:border-sky-800/60 bg-sky-50/80 dark:bg-sky-950/35 px-4 py-3 flex items-center gap-3 text-xs sm:text-sm text-sky-900 dark:text-sky-200">
            <Lock className="h-4 w-4 text-sky-600 dark:text-sky-400 shrink-0" />
            <span>
              Your revised application (Revision v{currentRevision?.versionNumber}) is currently under review. Correction tasks are displayed in read-only mode.
            </span>
          </div>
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
              Loading correction workspace...
            </p>
          </div>
        )}

        {!isLoading && (isError || !application) && (
          <ErrorState
            title="Unable to Load Required Corrections"
            message={
              isApiError(error)
                ? error.message
                : 'Failed to retrieve your correction tasks. Please try again.'
            }
            onRetry={() => refetch()}
          />
        )}

        {!isLoading && application && currentRevision && (
          <div className="space-y-6">
            {/* Application Header Metadata Strip */}
            <div className="rounded-2xl border border-line bg-surface p-4 sm:p-5 shadow-sm grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-4 items-center">
              <div className="flex items-center gap-3 min-w-0">
                <div className="h-10 w-10 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
                  <Building2 className="h-5 w-5" />
                </div>
                <div className="min-w-0">
                  <p className="text-xs font-bold text-content-primary truncate">
                    {application.college.name}
                  </p>
                  <p className="text-[11px] text-content-secondary font-mono">
                    {application.college.code} · Rev v{currentRevision.versionNumber}
                  </p>
                </div>
              </div>

              <div>
                <p className="text-[11px] text-content-secondary">Current Status</p>
                <span
                  className={`mt-1 inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-semibold border ${
                    isFrozen
                      ? 'bg-blue-50 text-blue-700 border-blue-200 dark:bg-blue-950/50 dark:text-blue-300 dark:border-blue-800/70'
                      : currentRevision.status === 'REJECTED'
                      ? 'bg-rose-50 text-rose-700 border-rose-200 dark:bg-rose-950/50 dark:text-rose-300 dark:border-rose-800/70'
                      : 'bg-amber-50 text-amber-800 border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800/70'
                  }`}
                >
                  {isFrozen
                    ? 'Under Review'
                    : isDraft && currentRevision.versionNumber > 1
                    ? 'Correction Draft'
                    : currentRevision.status.replace('_', ' ')}
                </span>
              </div>

              <div>
                <p className="text-[11px] text-content-secondary">
                  Action-Required Cycles
                </p>
                <p className="text-xs font-semibold text-content-primary mt-1 font-mono">
                  {application.resubmission.actionRequiredCount} of{' '}
                  {application.resubmission.maxActionRequired}
                </p>
              </div>

              <div>
                <p className="text-[11px] text-content-secondary">
                  Rejection Resubmissions
                </p>
                <p className="text-xs font-semibold text-content-primary mt-1 font-mono">
                  {application.resubmission.resubmissionCount} of{' '}
                  {application.resubmission.maxRejections}
                </p>
              </div>

              <div>
                <p className="text-[11px] text-content-secondary">Requested On</p>
                <p className="text-xs font-semibold text-content-primary mt-1 flex items-center gap-1.5">
                  <Calendar className="h-3.5 w-3.5 text-content-secondary shrink-0" />
                  <span>{requestedAtFormatted}</span>
                </p>
              </div>
            </div>

            {/* Start Correction Draft Prompt (only when eligible & not yet in draft) */}
            {canStartCorrection && (
              <div className="rounded-2xl border border-amber-200 dark:border-amber-800/60 bg-amber-50/75 dark:bg-amber-950/25 p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
                <div className="flex items-start gap-3">
                  <AlertCircle className="h-5 w-5 text-amber-600 dark:text-amber-400 shrink-0 mt-0.5" />
                  <div className="space-y-0.5">
                    <p className="text-sm font-semibold text-content-primary">
                      Open a Correction Draft to Make Changes
                    </p>
                    <p className="text-xs text-content-secondary">
                      Your previous submission (Revision v{currentRevision.versionNumber}) is locked. Start a correction draft (v{currentRevision.versionNumber + 1}) to edit institutional information or upload replacement documents.
                    </p>
                  </div>
                </div>
                <Button
                  type="button"
                  variant="primary"
                  size="sm"
                  onClick={handleStartCorrection}
                  isLoading={isStartingCorrection}
                  className="shrink-0"
                >
                  <RefreshCw className="h-3.5 w-3.5 mr-1.5" />
                  Start Correction Draft
                </Button>
              </div>
            )}

            {/* 2-Column Workspace */}
            <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
              {/* Left Column: Resolution Progress & Important Notes */}
              <div className="lg:col-span-4 space-y-6">
                {/* Resolution Progress Card */}
                <div className="rounded-2xl border border-line bg-surface p-5 shadow-sm space-y-4">
                  <div className="flex items-center justify-between gap-2">
                    <h2 className="text-sm font-semibold text-content-primary">
                      Resolution Progress
                    </h2>
                    <span className="text-sm font-bold text-primary">
                      {totalTasksCount > 0 ? `${progressPercent}%` : '—'}
                    </span>
                  </div>

                  {totalTasksCount > 0 ? (
                    <>
                      <div className="space-y-1.5">
                        <p className="text-xs text-content-secondary">
                          {addressedTasksCount} of {totalTasksCount} correction{' '}
                          {totalTasksCount === 1 ? 'item' : 'items'} addressed
                        </p>
                        <div className="h-2 w-full rounded-full bg-subtle overflow-hidden">
                          <div
                            className="h-full rounded-full bg-primary transition-all duration-300"
                            style={{ width: `${progressPercent}%` }}
                          />
                        </div>
                      </div>

                      <div className="space-y-3 pt-1 text-xs">
                        {infoIssues.length > 0 && (
                          <div className="flex items-start gap-2.5">
                            {infoAddressedCount === infoIssues.length ? (
                              <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400 shrink-0 mt-0.5" />
                            ) : (
                              <Clock className="h-4 w-4 text-amber-600 dark:text-amber-400 shrink-0 mt-0.5" />
                            )}
                            <div>
                              <p className="font-semibold text-content-primary">
                                Update Institutional Information
                              </p>
                              <p className="text-content-secondary">
                                {infoAddressedCount} of {infoIssues.length} items addressed
                              </p>
                            </div>
                          </div>
                        )}

                        {docIssues.length > 0 && (
                          <div className="flex items-start gap-2.5">
                            {docAddressedCount === docIssues.length ? (
                              <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400 shrink-0 mt-0.5" />
                            ) : (
                              <Clock className="h-4 w-4 text-amber-600 dark:text-amber-400 shrink-0 mt-0.5" />
                            )}
                            <div>
                              <p className="font-semibold text-content-primary">
                                Document Corrections
                              </p>
                              <p className="text-content-secondary">
                                {docAddressedCount} of {docIssues.length} items addressed
                              </p>
                            </div>
                          </div>
                        )}

                        {additionalDocs.length > 0 && (
                          <div className="flex items-start gap-2.5">
                            {addAddressedCount === additionalDocs.length ? (
                              <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400 shrink-0 mt-0.5" />
                            ) : (
                              <Clock className="h-4 w-4 text-amber-600 dark:text-amber-400 shrink-0 mt-0.5" />
                            )}
                            <div>
                              <p className="font-semibold text-content-primary">
                                Additional Document Requests
                              </p>
                              <p className="text-content-secondary">
                                {addAddressedCount} of {additionalDocs.length} items addressed
                              </p>
                            </div>
                          </div>
                        )}

                        <div className="flex items-start gap-2.5">
                          {isFrozen ? (
                            <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400 shrink-0 mt-0.5" />
                          ) : canSubmit ? (
                            <ClipboardCheck className="h-4 w-4 text-primary shrink-0 mt-0.5" />
                          ) : (
                            <Circle className="h-4 w-4 text-content-secondary/50 shrink-0 mt-0.5" />
                          )}
                          <div>
                            <p className="font-semibold text-content-primary">
                              Resubmit Application
                            </p>
                            <p className="text-content-secondary">
                              {isFrozen
                                ? 'Submitted for re-verification'
                                : canSubmit
                                ? 'Ready to resubmit for review'
                                : 'Complete required updates to resubmit'}
                            </p>
                          </div>
                        </div>
                      </div>
                    </>
                  ) : (
                    <p className="text-xs text-content-secondary leading-relaxed">
                      {hasHistoricalFeedback
                        ? 'Review the historical reviewer feedback and update your institutional information or documents before resubmitting.'
                        : 'No structured correction tasks are currently open for this revision.'}
                    </p>
                  )}
                </div>

                {/* Important Notes Card */}
                <div className="rounded-2xl border border-line bg-surface p-5 shadow-sm space-y-3">
                  <div className="flex items-center gap-2 pb-2 border-b border-line">
                    <Info className="h-4 w-4 text-primary" />
                    <h3 className="text-sm font-semibold text-content-primary">
                      Important Notes
                    </h3>
                  </div>
                  <ul className="space-y-2 text-xs text-content-secondary list-disc pl-4 leading-relaxed">
                    <li>Address each reviewer-requested item carefully before resubmitting.</li>
                    <li>Provide a clarification only where explicitly permitted by the reviewer.</li>
                    <li>Upload replacement files for rejected documents; uploaded files await reviewer re-verification.</li>
                    <li>Submitting locks the revision in read-only mode until review concludes.</li>
                  </ul>
                </div>
              </div>

              {/* Right Column: Tabs + Content */}
              <div className="lg:col-span-8 space-y-6">
                <div
                  role="tablist"
                  aria-label="Correction workspace sections"
                  className="border-b border-line flex flex-wrap items-center gap-6"
                >
                  <button
                    type="button"
                    role="tab"
                    aria-selected={activeTab === 'tasks'}
                    onClick={() => setActiveTab('tasks')}
                    className={`inline-flex items-center gap-2 pb-3 text-sm font-semibold border-b-2 transition-colors ${
                      activeTab === 'tasks'
                        ? 'border-primary text-primary'
                        : 'border-transparent text-content-secondary hover:text-content-primary'
                    }`}
                  >
                    <ClipboardCheck className="h-4 w-4" />
                    <span>Correction Tasks ({totalTasksCount})</span>
                  </button>

                  <button
                    type="button"
                    role="tab"
                    aria-selected={activeTab === 'summary'}
                    onClick={() => setActiveTab('summary')}
                    className={`inline-flex items-center gap-2 pb-3 text-sm font-semibold border-b-2 transition-colors ${
                      activeTab === 'summary'
                        ? 'border-primary text-primary'
                        : 'border-transparent text-content-secondary hover:text-content-primary'
                    }`}
                  >
                    <FileText className="h-4 w-4" />
                    <span>Application Summary</span>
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
                    <span>Revision History ({submittedRevisions.length})</span>
                  </button>
                </div>

                {activeTab === 'tasks' ? (
                  <div className="space-y-6">
                    {correctionRequests.length > 0 ? (
                      <StructuredCorrectionTasksCard
                        corrections={correctionRequests}
                        explanations={correctionExplanations}
                        onExplanationChange={(id, value) =>
                          setCorrectionExplanations((prev) => ({
                            ...prev,
                            [id]: value,
                          }))
                        }
                        onEditInfo={() => setIsEditProfileOpen(true)}
                        onUploadDocument={(cat, replacesDocId) =>
                          handleOpenUpload(cat, undefined, replacesDocId)
                        }
                        onReplaceDocument={(doc) =>
                          handleOpenUpload(doc.documentCategory, doc)
                        }
                        onPreviewDocument={handlePreview}
                        onDownloadDocument={handleDownload}
                        profile={currentRevision.profile}
                        activeDocuments={application.activeDocuments}
                        isEditable={isEditable}
                        isEmailVerified={isEmailVerified}
                      />
                    ) : hasHistoricalFeedback ? (
                      <div className="space-y-4">
                        <ReviewFeedbackCard
                          feedback={application.reviewFeedback}
                          status={currentRevision.status}
                        />
                        <div className="rounded-2xl border border-line bg-surface p-5 shadow-sm space-y-3">
                          <h3 className="text-sm font-semibold text-content-primary">
                            Update Required Items
                          </h3>
                          <p className="text-xs text-content-secondary leading-relaxed">
                            This revision uses reviewer feedback notes without individual structured tasks. Review the feedback above and update your institutional information or verification documents as requested.
                          </p>
                          <div className="flex flex-wrap gap-3 pt-1">
                            <Button
                              type="button"
                              variant="outline"
                              size="sm"
                              onClick={() =>
                                isEditable
                                  ? setIsEditProfileOpen(true)
                                  : navigate('/onboarding-status/institution')
                              }
                            >
                              <Building2 className="h-3.5 w-3.5 mr-1.5" />
                              {isEditable
                                ? 'Edit Institutional Info'
                                : 'View Institutional Info'}
                            </Button>
                            <Button
                              type="button"
                              variant="outline"
                              size="sm"
                              onClick={() =>
                                navigate('/onboarding-status/documents')
                              }
                            >
                              <FileCheck2 className="h-3.5 w-3.5 mr-1.5" />
                              Manage Verification Documents
                            </Button>
                          </div>
                        </div>
                      </div>
                    ) : (
                      <div className="rounded-2xl border border-dashed border-line bg-surface p-10 text-center space-y-3">
                        <CheckCircle2 className="h-10 w-10 text-emerald-600 dark:text-emerald-400 mx-auto" />
                        <h3 className="text-base font-semibold text-content-primary">
                          No Required Corrections
                        </h3>
                        <p className="text-xs text-content-secondary max-w-md mx-auto">
                          There are currently no correction requests on this application revision.
                        </p>
                        <div className="pt-1">
                          <Button
                            type="button"
                            variant="outline"
                            size="sm"
                            onClick={() =>
                              navigate('/onboarding-status/application-status')
                            }
                          >
                            Return to Application Status
                          </Button>
                        </div>
                      </div>
                    )}
                  </div>
                ) : activeTab === 'summary' ? (
                  <div className="space-y-6">
                    <CollegeProfileCard
                      profile={currentRevision.profile}
                      collegeCode={application.college.code}
                      isEditable={isEditable}
                      onEdit={() => setIsEditProfileOpen(true)}
                    />
                  </div>
                ) : (
                  <div className="rounded-2xl border border-line bg-surface p-5 sm:p-6 shadow-sm space-y-4">
                    <div className="flex items-center justify-between gap-2 pb-3 border-b border-line">
                      <div className="flex items-center gap-2">
                        <History className="h-4 w-4 text-primary" />
                        <h3 className="text-base font-semibold text-content-primary">
                          Revision &amp; Submission History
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
                      <p className="text-xs text-content-secondary py-4 text-center">
                        No submitted revisions recorded yet.
                      </p>
                    ) : (
                      <div className="space-y-3">
                        {submittedRevisions.map((rev) => (
                          <div
                            key={rev.id}
                            className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 rounded-xl border border-line bg-subtle/40 p-4 text-xs"
                          >
                            <div>
                              <p className="font-semibold text-content-primary">
                                Revision v{rev.versionNumber} —{' '}
                                {rev.status.replace('_', ' ')}
                              </p>
                              <p className="text-content-secondary">
                                {rev.submittedForReviewAt
                                  ? `Submitted on ${new Date(
                                      rev.submittedForReviewAt
                                    ).toLocaleString()}`
                                  : ''}
                              </p>
                            </div>
                            {rev.reviewedAt && (
                              <span className="text-content-secondary shrink-0">
                                Reviewed on{' '}
                                {new Date(rev.reviewedAt).toLocaleString()}
                              </span>
                            )}
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                )}
              </div>
            </div>

            {/* Contextual Bottom Action Bar */}
            <div className="rounded-2xl border border-line bg-surface px-5 py-4 shadow-sm flex flex-col sm:flex-row sm:items-center justify-between gap-4">
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => navigate('/onboarding-status/application-status')}
              >
                <ArrowLeft className="h-3.5 w-3.5 mr-1.5" />
                Back to Application Status
              </Button>

              <div className="flex flex-wrap items-center gap-3">
                {isEditable &&
                  correctionRequests.some((c) => c.clarificationAllowed) && (
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      disabled={isSavingExplanations || !currentRevision?.profile}
                      isLoading={isSavingExplanations}
                      onClick={() => {
                        if (!currentRevision?.profile) return;
                        setActionError(null);
                        setExplanationsSavedNotice(false);
                        saveDraftProfile(
                          {
                            ...currentRevision.profile,
                            expectedDraftVersion:
                              currentRevision.draftVersion ?? 0,
                            correctionExplanations,
                          },
                          {
                            onSuccess: () => setExplanationsSavedNotice(true),
                            onError: (err: unknown) => {
                              setActionError(
                                isApiError(err)
                                  ? err.message ||
                                      'Failed to save draft explanations.'
                                  : 'Failed to save draft explanations.'
                              );
                            },
                          }
                        );
                      }}
                    >
                      {explanationsSavedNotice
                        ? 'Draft Explanations Saved'
                        : 'Save Draft Explanations'}
                    </Button>
                  )}

                {isEditable && (
                  <span className="inline-flex items-center gap-1.5 text-xs text-content-secondary">
                    <CheckCircle2 className="h-3.5 w-3.5 text-emerald-600 dark:text-emerald-400 shrink-0" />
                    <span>Profile and document changes are saved immediately</span>
                  </span>
                )}

                {canStartCorrection ? (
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
                ) : isEditable ? (
                  <Button
                    type="button"
                    variant="primary"
                    size="sm"
                    onClick={() => setIsSubmitModalOpen(true)}
                    disabled={!canSubmit || isSubmittingApplication}
                    isLoading={isSubmittingApplication}
                  >
                    <Send className="h-3.5 w-3.5 mr-1.5" />
                    Resubmit for Review
                  </Button>
                ) : null}
              </div>
            </div>

            {/* Modals */}
            {currentRevision.profile && isEditable && (
              <EditProfileModal
                isOpen={isEditProfileOpen}
                onClose={() => setIsEditProfileOpen(false)}
                profile={currentRevision.profile}
                collegeCode={application.college.code}
                expectedDraftVersion={currentRevision.draftVersion ?? 0}
                correctionExplanations={correctionExplanations}
              />
            )}

            {isEditable && (
              <DocumentUploadModal
                isOpen={isUploadModalOpen}
                onClose={handleCloseUpload}
                existingReplacingDoc={replacingDoc}
                replacesDocumentIdOverride={replacingDocumentId}
                initialCategory={uploadCategory}
                allowedCategories={docReqs.allowedUploadCategories}
                expectedDraftVersion={currentRevision.draftVersion ?? 0}
              />
            )}

            {isEditable && (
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

            <RevisionHistoryDrawer
              isOpen={isHistoryDrawerOpen}
              onClose={() => setIsHistoryDrawerOpen(false)}
              revisionHistory={application.revisionHistory}
            />

            {/* Authenticated Document Preview Modal */}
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
