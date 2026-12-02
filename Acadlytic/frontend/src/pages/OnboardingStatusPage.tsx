import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useQueryClient } from '@tanstack/react-query';
import {
  Ban,
  Building2,
  CheckCircle2,
  ChevronRight,
  Circle,
  Clock,
  FileText,
  History,
  Hourglass,
  Info,
  Lock,
  ShieldAlert,
} from 'lucide-react';
import authCampusIllustration from '@/assets/auth-campus-illustration.webp';
import { PageContainer } from '@/components/layout/PageContainer';
import { LoadingSpinner } from '@/components/ui/LoadingSpinner';
import { ErrorState } from '@/components/ui/ErrorState';
import { Button } from '@/components/ui/Button';
import { Alert } from '@/components/ui/Alert';
import { ResendVerificationButton } from '@/components/verification/ResendVerificationButton';
import { useAuthStore } from '@/stores/authStore';
import { authService } from '@/services/authService';
import { queryKeys } from '@/services/queryKeys';
import {
  isApplicationFrozenInReview,
  isDraftEditable,
  useCreateCorrectionDraft,
  useMyApplication,
  useSubmitApplication,
} from '@/hooks/useOnboarding';
import {
  CollegeProfileCard,
  DocumentManagementSection,
  EditProfileModal,
  OnboardingChecklistCard,
  OnboardingStatusBanner,
  ReviewFeedbackCard,
  RevisionHistoryDrawer,
  StructuredCorrectionTasksCard,
  SubmitApplicationModal,
} from '@/components/onboarding';
import { SuspendedCollegeCard } from '@/components/activation/SuspendedCollegeCard';
import { isApiError } from '@/services/api';
import { computeDocumentRequirements } from '@/utils/documentRequirements';

export type OnboardingSection =
  | 'overview'
  | 'institution'
  | 'status'
  | 'history'
  | 'corrections';

interface OnboardingStatusPageProps {
  section?: OnboardingSection;
}

export const OnboardingStatusPage: React.FC<OnboardingStatusPageProps> = ({
  section = 'overview',
}) => {
  const { user } = useAuthStore();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  // Modal and drawer UI states
  const [isEditProfileOpen, setIsEditProfileOpen] = useState(false);
  const [isSubmitModalOpen, setIsSubmitModalOpen] = useState(false);
  const [isHistoryDrawerOpen, setIsHistoryDrawerOpen] = useState(false);
  const [actionError, setActionError] = useState<string | null>(null);
  const [isTransitioning, setIsTransitioning] = useState(false);
  const [correctionExplanations, setCorrectionExplanations] = useState<Record<number, string>>({});

  // Approval and activation state derivations
  const isApproved = user?.collegeApprovalStatus === 'APPROVED';
  const isActive = user?.collegeStatus === 'ACTIVE';
  const isUnlocked = user?.managementUnlocked === true;

  // 1. Fetch the authoritative restricted dashboard aggregate
  const {
    data: application,
    isLoading,
    isError,
    error,
    refetch,
  } = useMyApplication();

  // 2. Live approval synchronization: when application reflects approved & active in polling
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

  // 3. Mutation hooks
  const { mutate: createCorrectionDraft, isPending: isStartingCorrection } =
    useCreateCorrectionDraft();
  const { mutate: submitApplication, isPending: isSubmittingApplication } =
    useSubmitApplication();

  // 4. Unconditional navigation effect for approved and unlocked institution administrator
  useEffect(() => {
    if (isApproved && isActive && isUnlocked) {
      navigate('/college/dashboard', { replace: true });
    }
  }, [isApproved, isActive, isUnlocked, navigate]);

  // Build real Recent Activity items from revision history and active documents (strictly before early returns)
  const recentActivityItems = React.useMemo(() => {
    if (!application) return [];
    const items: Array<{
      id: string;
      label: string;
      timestamp: string;
      sortTime: number;
      status: 'completed' | 'in_progress' | 'warning';
    }> = [];

    application.revisionHistory.forEach((rev) => {
      const ts = rev.reviewedAt || rev.submittedForReviewAt;
      items.push({
        id: `rev-${rev.id}`,
        label:
          rev.status === 'APPROVED'
            ? `Revision v${rev.versionNumber} approved`
            : rev.status === 'ACTION_REQUIRED'
              ? `Revision v${rev.versionNumber} returned for action`
              : rev.status === 'REJECTED'
                ? `Revision v${rev.versionNumber} rejected`
                : rev.submittedForReviewAt
                  ? `Revision v${rev.versionNumber} submitted for review`
                  : `Revision v${rev.versionNumber} draft active`,
        timestamp: ts
          ? new Date(ts).toLocaleString(undefined, {
            month: 'short',
            day: 'numeric',
            year: 'numeric',
            hour: 'numeric',
            minute: '2-digit',
          })
          : 'In progress',
        sortTime: ts ? new Date(ts).getTime() : Date.now(),
        status:
          rev.status === 'APPROVED' || rev.submittedForReviewAt
            ? 'completed'
            : rev.status === 'ACTION_REQUIRED' || rev.status === 'REJECTED'
              ? 'warning'
              : 'in_progress',
      });
    });

    application.activeDocuments.forEach((doc) => {
      const time = new Date(doc.createdAt).getTime();
      items.push({
        id: `doc-${doc.id}`,
        label: `Uploaded ${doc.originalFilename}`,
        timestamp: new Date(doc.createdAt).toLocaleString(undefined, {
          month: 'short',
          day: 'numeric',
          year: 'numeric',
          hour: 'numeric',
          minute: '2-digit',
        }),
        sortTime: time,
        status: 'completed',
      });
    });

    return items.sort((a, b) => b.sortTime - a.sortTime).slice(0, 4);
  }, [application]);

  const isEmailVerified = Boolean(
    user?.emailVerified ?? application?.checklist?.emailVerified ?? false
  );

  // 5. Approved institution redirection state (rendered strictly after all hooks execute)
  if (isApproved && isActive && isUnlocked) {
    return (
      <PageContainer
        title="College Onboarding Status"
        subtitle="Review the approval and verification progress of your affiliated institution."
        maxWidth="5xl"
      >
        <div className="py-24 flex flex-col items-center justify-center gap-3">
          <LoadingSpinner size="lg" />
          <p className="text-sm text-slate-500 font-medium">
            Redirecting to College Dashboard...
          </p>
        </div>
      </PageContainer>
    );
  }

  // 5. Account suspension or inactivity handling
  const isSuspendedOrInactive =
    isApiError(error) &&
    (error.errorCode === 'COLLEGE_SUSPENDED' ||
      error.errorCode === 'COLLEGE_INACTIVE');

  if (isSuspendedOrInactive && isApiError(error)) {
    return (
      <PageContainer
        title="College Onboarding Status"
        subtitle="Review the approval and verification progress of your affiliated institution."
        maxWidth="5xl"
      >
        <SuspendedCollegeCard
          status={error.errorCode}
          errorMessage={error.message}
        />
      </PageContainer>
    );
  }

  // 6. Permanent rejection handling (strictly check errorCode, avoiding generic 403 collisions)
  const isPermanentRejection =
    isApiError(error) &&
    error.errorCode === 'REGISTRATION_PERMANENTLY_REJECTED';

  if (isPermanentRejection) {
    return (
      <PageContainer
        title="College Onboarding Status"
        subtitle="Review the approval and verification progress of your affiliated institution."
        maxWidth="5xl"
      >
        <div className="bg-white border border-rose-200 rounded-xl shadow-sm p-8 text-center space-y-5 my-8">
          <div className="inline-flex p-3 rounded-full bg-rose-100 text-rose-600 mb-2">
            <Ban className="h-10 w-10" />
          </div>
          <div className="space-y-2">
            <h2 className="text-2xl font-bold text-slate-900 tracking-tight">
              Registration Application Permanently Rejected
            </h2>
            <p className="text-sm text-slate-600 max-w-lg mx-auto leading-relaxed">
              This college registration application has been permanently rejected by the Super Admin team, or has exhausted all available resubmission attempts.
            </p>
          </div>
          <div className="bg-rose-50 border border-rose-200 text-rose-900 rounded-lg p-4 text-xs max-w-md mx-auto text-left space-y-1">
            <div className="font-semibold flex items-center gap-1.5">
              <ShieldAlert className="h-4 w-4 text-rose-600" />
              <span>Account Notice:</span>
            </div>
            <p>
              No further correction revisions may be created for this institution. Please reach out to Acadlytic institutional support for guidance or re-application instructions.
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

  // 7. Transitioning display
  if (isTransitioning) {
    return (
      <PageContainer
        title="College Onboarding Status"
        subtitle="Review the approval and verification progress of your affiliated institution."
        maxWidth="5xl"
      >
        <div className="bg-white border border-emerald-200 rounded-2xl shadow-sm p-12 text-center space-y-4 my-8">
          <div className="inline-flex p-4 rounded-full bg-emerald-100 text-emerald-600 mb-2">
            <CheckCircle2 className="h-12 w-12 animate-pulse" />
          </div>
          <h2 className="text-2xl font-bold text-slate-900 tracking-tight">
            Application Approved!
          </h2>
          <p className="text-sm text-slate-600 max-w-md mx-auto leading-relaxed">
            Your institution registration has been officially approved. Synchronizing credentials and redirecting to your active College Dashboard...
          </p>
          <div className="pt-2 flex justify-center">
            <LoadingSpinner size="md" />
          </div>
        </div>
      </PageContainer>
    );
  }

  // Handlers
  const handleStartCorrection = () => {
    setActionError(null);
    createCorrectionDraft(undefined, {
      onError: (err: unknown) => {
        if (isApiError(err)) {
          setActionError(
            err.message || 'Failed to initialize correction draft.'
          );
        } else {
          setActionError('An unexpected error occurred. Please try again.');
        }
      },
    });
  };

  const handleOpenSubmit = () => {
    setActionError(null);
    setIsSubmitModalOpen(true);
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
        },
        onError: (err: unknown) => {
          if (isApiError(err)) {
            setActionError(err.message || 'Failed to submit application.');
          } else {
            setActionError('An unexpected error occurred. Please try again.');
          }
        },
      });
  };

  // Computed state when application data is available
  const currentRevision = application?.currentRevision;
  const isDraft = isDraftEditable(currentRevision);
  const isEditable = isDraft;
  const isFrozen = isApplicationFrozenInReview(
    currentRevision,
    application?.checklist
  );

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
  const correctionRequests =
    (application as { correctionRequests?: import('@/types').CorrectionRequestDto[] } | undefined)
      ?.correctionRequests ?? [];
  const openDocCorrectionsCount = correctionRequests.filter(
    (c) =>
      (c.targetType === 'ADDITIONAL_DOCUMENT' || c.targetType === 'DOCUMENT_ISSUE') &&
      (c.resolutionStatus === 'OPEN' || c.resolutionStatus === 'REJECTED')
  ).length;
  const openInfoCorrectionsCount = correctionRequests.filter(
    (c) =>
      c.targetType === 'INFO_ISSUE' &&
      (c.resolutionStatus === 'OPEN' || c.resolutionStatus === 'REJECTED')
  ).length;
  const conditionalDocsCount =
    application?.activeDocuments.filter(
      (d) =>
        d.documentCategory !== 'UNIVERSITY_AFFILIATION_CERTIFICATE' &&
        d.documentCategory !== 'AUTHORIZED_SIGNATORY_ID'
    ).length ?? 0;

  const docReqs = computeDocumentRequirements(
    application?.activeDocuments ?? [],
    correctionRequests,
    application?.checklist
  );
  const docsComplete = Boolean(
    application?.checklist?.requiredDocumentsUploaded ||
    docReqs.mandatoryUploadedCount >= 2
  );
  const hasConditionalRequirement = docReqs.hasRequestedAdditional;
  const conditionalComplete =
    hasConditionalRequirement && !docReqs.hasOpenAdditionalRequests;
  const reviewSubmitted = Boolean(isFrozen || currentRevision?.status === 'APPROVED');

  // Optional documents must not reduce required completion.
  const totalProgressSteps = hasConditionalRequirement ? 4 : 3;
  const completedStepsCount =
    (hasProfileCompleted ? 1 : 0) +
    (docsComplete ? 1 : 0) +
    (conditionalComplete ? 1 : 0) +
    (reviewSubmitted ? 1 : 0);
  const setupProgressPercent = Math.round((completedStepsCount / totalProgressSteps) * 100);

  const canSubmitNow = Boolean(
    application?.checklist?.canSubmitForReview && isDraft && !isFrozen
  );

  const nextAction = !isEmailVerified
    ? {
      title: 'Verify your College Owner email address.',
      description: 'Confirm your email address to unlock document uploads and application submission.',
      cta: null as string | null,
      onClick: undefined as (() => void) | undefined,
    }
    : currentRevision?.status === 'ACTION_REQUIRED' && !isEditable
      ? {
        title: 'Start your correction draft.',
        description: 'Review the requested changes and open a correction draft to update your application.',
        cta: isStartingCorrection ? 'Starting...' : 'Start Correction',
        onClick: handleStartCorrection,
      }
      : !hasProfileCompleted && isEditable
        ? {
          title: 'Complete your institutional information.',
          description: 'Fill in your college address, affiliation, and contact details.',
          cta: 'Continue',
          onClick: () => setIsEditProfileOpen(true),
        }
        : mandatoryDocsCount < 2 && isEditable
          ? {
            title: 'Upload mandatory verification documents.',
            description: 'Upload both University Affiliation Certificate and Authorized Signatory ID.',
            cta: 'Continue',
            onClick: () => navigate('/onboarding-status/documents'),
          }
          : (openDocCorrectionsCount > 0 || openInfoCorrectionsCount > 0) && isEditable
            ? {
              title: 'Address requested correction items.',
              description: 'Resolve the reviewer-requested corrections below before resubmitting.',
              cta: openDocCorrectionsCount > 0 ? 'Upload Document' : 'Edit Info',
              onClick: () =>
                openDocCorrectionsCount > 0
                  ? navigate('/onboarding-status/documents')
                  : setIsEditProfileOpen(true),
            }
            : canSubmitNow
              ? {
                title: 'Review and submit your application.',
                description: 'All mandatory requirements are ready. Submit your application for verification.',
                cta: 'Continue',
                onClick: handleOpenSubmit,
              }
              : null;

  const goToDocumentsWorkspace = () => {
    navigate('/onboarding-status/documents');
  };

  const progressPill = isFrozen
    ? {
      label: 'Under Review',
      classes:
        'bg-blue-50 text-blue-700 border-blue-200 dark:bg-blue-950/60 dark:text-blue-300 dark:border-blue-700/70',
    }
    : currentRevision?.status === 'ACTION_REQUIRED'
      ? {
        label: 'Action Required',
        classes:
          'bg-amber-50 text-amber-800 border-amber-200 dark:bg-amber-950/60 dark:text-amber-300 dark:border-amber-700/70',
      }
      : canSubmitNow
        ? {
          label: 'Ready to Submit',
          classes:
            'bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800/70',
        }
        : {
          label: 'In Progress',
          classes:
            'bg-blue-50 text-blue-700 border-blue-200 dark:bg-blue-950/60 dark:text-blue-300 dark:border-blue-700/70',
        };

  return (
    <PageContainer maxWidth="7xl">
      <div className="space-y-6">
        {/* Workspace Breadcrumb & Header */}
        <div className="space-y-3">
          <nav
            aria-label="Breadcrumb"
            className="flex items-center gap-1.5 text-xs text-content-secondary"
          >
            <span>Application</span>
            <ChevronRight className="h-3.5 w-3.5" />
            <span className="font-semibold text-primary">
              {section === 'institution'
                ? 'Institutional Information'
                : section === 'status'
                  ? 'Application Status'
                  : section === 'history'
                    ? 'Review & History'
                    : section === 'corrections'
                      ? 'Required Corrections'
                      : 'Onboarding & Setup'}
            </span>
          </nav>

          <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
            <div className="flex items-start gap-3.5">
              <div className="h-11 w-11 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
                <Building2 className="h-5 w-5" />
              </div>
              <div>
                <h1 className="text-xl sm:text-2xl font-bold tracking-tight text-content-primary">
                  {section === 'institution'
                    ? 'Institutional Information'
                    : section === 'history'
                      ? 'Review & History'
                      : section === 'corrections'
                        ? 'Required Corrections'
                        : isFrozen
                          ? 'Institutional Onboarding Application'
                          : 'Institutional Onboarding Workspace'}
                </h1>
                <p className="text-sm text-content-secondary mt-0.5">
                  {section === 'institution'
                    ? "View and manage your institution's registration information."
                    : section === 'history'
                      ? 'View your submission timeline, review feedback, and revision history.'
                      : section === 'corrections'
                        ? 'Address reviewer-requested items before resubmitting your application.'
                        : isFrozen
                          ? 'Application for institutional registration and verification.'
                          : 'Set up your institution, provide verification documents and submit your application for review.'}
                </p>
              </div>
            </div>
          </div>
        </div>
        {/* Unverified Email Warning Banner */}
        {!isEmailVerified && (
          <Alert
            variant="warning"
            title="Action Required: Verify Your Email Address"
          >
            <div className="space-y-3">
              <p>
                A verification link was sent to your College Owner email address ({user?.email}). You must verify your email address to unlock document upload and submit your application for Super Admin review.
              </p>
              <div className="pt-1">
                <ResendVerificationButton />
              </div>
            </div>
          </Alert>
        )}

        {/* Global Action Error Alert */}
        {actionError && (
          <Alert
            variant="error"
            title="Action Failed"
            className="text-xs"
          >
            {actionError}
          </Alert>
        )}

        {/* Loading state indicator */}
        {isLoading && (
          <div className="py-24 flex flex-col items-center justify-center gap-3">
            <LoadingSpinner size="lg" />
            <p className="text-sm text-content-secondary font-medium">
              Loading institutional onboarding application...
            </p>
          </div>
        )}

        {/* Error state indicator */}
        {!isLoading && (isError || !application) && (
          <div className="my-8">
            <ErrorState
              title="Unable to Load Registration Status"
              message={
                isApiError(error)
                  ? error.message
                  : 'Failed to retrieve your institution registration details. Please try again.'
              }
              onRetry={() => refetch()}
            />
          </div>
        )}

        {/* Main application dashboard content */}
        {!isLoading && application && currentRevision && (
          <>
            {/* Status Lifecycle Header Banner (shown for frozen, action required, rejected, or multi-revision workflows) */}
            {(isFrozen ||
              currentRevision.status !== 'PENDING' ||
              currentRevision.versionNumber > 1) && (
                <OnboardingStatusBanner
                  application={application}
                  onStartCorrection={handleStartCorrection}
                  isStartingCorrection={isStartingCorrection}
                  onOpenHistory={() => setIsHistoryDrawerOpen(true)}
                />
              )}

            {section === 'institution' ? (
              <div className="space-y-6">
                <CollegeProfileCard
                  profile={currentRevision.profile}
                  collegeCode={application.college.code}
                  isEditable={isEditable}
                  onEdit={() => setIsEditProfileOpen(true)}
                />
              </div>
            ) : section === 'history' ? (
              <div className="space-y-6">
                <ReviewFeedbackCard
                  feedback={application.reviewFeedback}
                  status={currentRevision.status}
                />
                <div className="rounded-2xl border border-line bg-surface p-5 sm:p-6 shadow-sm space-y-4">
                  <div className="flex items-center justify-between gap-2 pb-3 border-b border-line">
                    <div className="flex items-center gap-2.5">
                      <History className="h-5 w-5 text-primary" />
                      <h3 className="text-base font-semibold text-content-primary">
                        Revision &amp; Submission History
                      </h3>
                    </div>
                    {application.revisionHistory.some((r) => Boolean(r.submittedForReviewAt)) && (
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
                  {application.revisionHistory.filter((r) => Boolean(r.submittedForReviewAt)).length === 0 ? (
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
                      {application.revisionHistory
                        .filter((r) => Boolean(r.submittedForReviewAt))
                        .map((rev) => (
                          <div
                            key={rev.id}
                            className="flex items-start justify-between gap-3 rounded-xl border border-line bg-subtle/40 p-3.5 text-xs"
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
                                Reviewed {new Date(rev.reviewedAt).toLocaleDateString()}
                              </span>
                            )}
                          </div>
                        ))}
                    </div>
                  )}
                </div>
              </div>
            ) : section === 'corrections' ? (
              <div className="space-y-6">
                <ReviewFeedbackCard
                  feedback={application.reviewFeedback}
                  status={currentRevision.status}
                />
                <StructuredCorrectionTasksCard
                  corrections={correctionRequests}
                  explanations={correctionExplanations}
                  onExplanationChange={(id, value) =>
                    setCorrectionExplanations((prev) => ({ ...prev, [id]: value }))
                  }
                  onEditInfo={() => setIsEditProfileOpen(true)}
                  onUploadDocument={goToDocumentsWorkspace}
                  isEditable={isEditable}
                />
              </div>
            ) : section === 'status' && !isFrozen ? (
              <div className="space-y-6">
                <OnboardingChecklistCard
                  checklist={application.checklist}
                  isEmailVerified={isEmailVerified}
                  isFrozen={isFrozen}
                  isDraft={isDraft}
                  status={currentRevision.status}
                  hasProfileCompleted={hasProfileCompleted}
                  mandatoryDocsCount={mandatoryDocsCount}
                  activeDocuments={application.activeDocuments}
                  corrections={correctionRequests}
                  nextAction={nextAction}
                  onEditProfile={() => setIsEditProfileOpen(true)}
                  onOpenUploadModal={goToDocumentsWorkspace}
                  onSubmitForReview={handleOpenSubmit}
                  onScrollToDocuments={goToDocumentsWorkspace}
                  isSubmitting={isSubmittingApplication}
                  isStartingCorrection={isStartingCorrection}
                />
                <ReviewFeedbackCard
                  feedback={application.reviewFeedback}
                  status={currentRevision.status}
                />
              </div>
            ) : isFrozen ? (
              /* A3 — Dedicated Read-Only Under Review Experience */
              <div className="space-y-6">
                <div className="rounded-2xl border border-blue-200 dark:border-blue-800/60 bg-gradient-to-r from-blue-50/90 to-indigo-50/60 dark:from-blue-950/40 dark:to-indigo-950/30 p-5 sm:p-6 shadow-sm">
                  <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
                    <div className="flex items-start gap-4">
                      <div className="h-12 w-12 rounded-xl bg-blue-100 dark:bg-blue-900/60 text-blue-600 dark:text-blue-300 flex items-center justify-center shrink-0">
                        <Hourglass className="h-6 w-6" />
                      </div>
                      <div>
                        <h2 className="text-lg font-bold text-content-primary">
                          Under Review — Pending Verification
                        </h2>
                        <p className="text-sm text-content-secondary mt-0.5">
                          Your application has been submitted and is currently locked for Super Admin verification.
                        </p>
                      </div>
                    </div>
                    <div className="inline-flex items-center gap-2 rounded-xl border border-line bg-surface px-4 py-2.5 text-xs font-medium text-content-primary shrink-0">
                      <Lock className="h-3.5 w-3.5 text-blue-600 dark:text-blue-400" />
                      <span>Read-Only (Revision v{currentRevision.versionNumber})</span>
                    </div>
                  </div>
                </div>

                <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
                  <div className="lg:col-span-7 space-y-6">
                    <div className="rounded-2xl border border-line bg-surface p-5 sm:p-6 shadow-sm">
                      <div className="flex items-center justify-between gap-2 mb-4">
                        <div className="flex items-center gap-2">
                          <FileText className="h-4 w-4 text-primary" />
                          <h3 className="text-sm font-semibold text-content-primary">Application Summary</h3>
                        </div>
                        <span className="inline-flex items-center gap-1 rounded-full bg-blue-50 dark:bg-blue-950/60 border border-blue-200 dark:border-blue-800/70 px-2.5 py-0.5 text-xs font-medium text-blue-700 dark:text-blue-300">
                          <Lock className="h-3 w-3" /> Read-Only
                        </span>
                      </div>
                      <dl className="grid grid-cols-2 sm:grid-cols-4 gap-4 text-xs">
                        <div>
                          <dt className="text-content-secondary">Institution</dt>
                          <dd className="font-semibold text-content-primary mt-0.5 truncate">{application.college.name}</dd>
                        </div>
                        <div>
                          <dt className="text-content-secondary">College Code</dt>
                          <dd className="font-semibold text-content-primary mt-0.5">{application.college.code}</dd>
                        </div>
                        <div>
                          <dt className="text-content-secondary">Submitted On</dt>
                          <dd className="font-semibold text-content-primary mt-0.5">
                            {currentRevision.submittedForReviewAt
                              ? new Date(currentRevision.submittedForReviewAt).toLocaleDateString()
                              : 'Submitted'}
                          </dd>
                        </div>
                        <div>
                          <dt className="text-content-secondary">Current Stage</dt>
                          <dd className="font-semibold text-content-primary mt-0.5">Under Review</dd>
                        </div>
                      </dl>
                    </div>

                    <CollegeProfileCard
                      profile={currentRevision.profile}
                      collegeCode={application.college.code}
                      isEditable={false}
                      onEdit={() => { }}
                    />

                    <DocumentManagementSection
                      documents={application.activeDocuments}
                      isEditable={false}
                      isEmailVerified={isEmailVerified}
                      onUploadClick={() => { }}
                      onReplaceClick={() => { }}
                      onDeleteClick={() => { }}
                    />
                  </div>

                  <div className="lg:col-span-5 space-y-6">
                    <div className="rounded-2xl border border-line bg-surface p-5 sm:p-6 shadow-sm space-y-4">
                      <div className="flex items-center justify-between">
                        <div className="flex items-center gap-2">
                          <History className="h-4 w-4 text-primary" />
                          <h3 className="text-sm font-semibold text-content-primary">Submission Timeline</h3>
                        </div>
                        <Button type="button" variant="outline" size="sm" onClick={() => setIsHistoryDrawerOpen(true)}>
                          View All
                        </Button>
                      </div>
                      <div className="space-y-3">
                        {application.revisionHistory.slice(0, 4).map((rev) => (
                          <div key={rev.id} className="flex items-start gap-3 text-xs">
                            <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400 shrink-0 mt-0.5" />
                            <div className="min-w-0 flex-1">
                              <p className="font-medium text-content-primary">
                                Revision v{rev.versionNumber} — {rev.status.replace('_', ' ')}
                              </p>
                              <p className="text-content-secondary">
                                {rev.submittedForReviewAt
                                  ? new Date(rev.submittedForReviewAt).toLocaleString()
                                  : 'Draft initialized'}
                              </p>
                            </div>
                          </div>
                        ))}
                      </div>
                    </div>

                    <div className="rounded-2xl border border-line bg-surface p-5 sm:p-6 shadow-sm space-y-3">
                      <div className="flex items-center gap-2">
                        <Info className="h-4 w-4 text-primary" />
                        <h3 className="text-sm font-semibold text-content-primary">What Happens Next?</h3>
                      </div>
                      <ul className="space-y-2.5 text-xs text-content-secondary">
                        <li className="flex items-start gap-2">
                          <CheckCircle2 className="h-3.5 w-3.5 text-primary shrink-0 mt-0.5" />
                          <span>The Acadlytic Super Admin team reviews your institutional details and uploaded documents.</span>
                        </li>
                        <li className="flex items-start gap-2">
                          <CheckCircle2 className="h-3.5 w-3.5 text-primary shrink-0 mt-0.5" />
                          <span>If corrections are needed, you will receive a structured list of items to update.</span>
                        </li>
                        <li className="flex items-start gap-2">
                          <CheckCircle2 className="h-3.5 w-3.5 text-primary shrink-0 mt-0.5" />
                          <span>Once approved and active, your full College Owner workspace unlocks automatically.</span>
                        </li>
                      </ul>
                    </div>
                  </div>
                </div>
              </div>
            ) : (
              /* A1 + A2 + A4 + C1 + C4 — Guided Onboarding Workspace */
              <div className="space-y-6">
                {/* Welcome Banner + Setup Progress Hero */}
                <div className="grid grid-cols-1 lg:grid-cols-12 rounded-2xl border border-line bg-surface overflow-hidden shadow-sm">
                  <div className="lg:col-span-7 flex flex-col sm:flex-row sm:items-stretch justify-between gap-4 bg-gradient-to-br from-blue-50/95 via-blue-50/45 to-indigo-50/70 dark:from-blue-950/45 dark:via-surface dark:to-indigo-950/30">
                    <div className="flex-1 min-w-0 p-6 sm:p-8 flex flex-col justify-center space-y-2.5">
                      <h2 className="text-2xl sm:text-[28px] font-bold text-content-primary tracking-tight leading-tight">
                        Welcome to Acadlytic!
                      </h2>
                      <p className="text-sm text-content-secondary leading-relaxed max-w-md">
                        Let&apos;s get your institution onboarded. Complete the essential setup steps and submit your application for verification.
                      </p>
                      <div className="pt-1 flex flex-wrap items-center gap-2">
                        <span className="inline-flex items-center gap-1.5 rounded-full bg-surface/90 dark:bg-subtle border border-line px-3 py-1 text-xs font-medium text-content-primary shadow-xs">
                          <span>{application.college.name}</span>
                          <span className="text-content-secondary font-mono">({application.college.code})</span>
                        </span>
                      </div>
                    </div>
                    <div className="hidden sm:flex sm:w-48 md:w-56 lg:w-52 xl:w-64 shrink-0 items-end justify-end overflow-hidden pointer-events-none select-none">
                      <img
                        src={authCampusIllustration}
                        alt=""
                        aria-hidden="true"
                        className="w-full h-auto max-h-48 object-contain object-bottom opacity-95 dark:opacity-45"
                      />
                    </div>
                  </div>

                  <div className="lg:col-span-5 p-5 sm:p-6 border-t lg:border-t-0 lg:border-l border-line bg-surface flex flex-col justify-between gap-4">
                    <div className="space-y-3">
                      <div className="flex items-start justify-between gap-3">
                        <div>
                          <p className="text-sm font-semibold text-content-primary">Setup Progress</p>
                          <div className="flex flex-wrap items-baseline gap-x-2 gap-y-0.5 mt-1">
                            <span className="text-2xl sm:text-[28px] font-bold text-content-primary tracking-tight leading-none">
                              {setupProgressPercent}%
                            </span>
                            <span className="text-xs text-content-secondary">
                              ({completedStepsCount} of {totalProgressSteps} required steps completed)
                            </span>
                          </div>
                        </div>
                        <span
                          className={`inline-flex items-center px-2.5 py-1 rounded-full text-xs font-semibold border shrink-0 ${progressPill.classes}`}
                        >
                          {progressPill.label}
                        </span>
                      </div>

                      <div className="h-2 w-full rounded-full bg-subtle overflow-hidden">
                        <div
                          className="h-full rounded-full bg-primary transition-all duration-300"
                          style={{ width: `${setupProgressPercent}%` }}
                        />
                      </div>
                    </div>

                    <div className="space-y-2.5 text-xs pt-1">
                      <div className="flex items-center justify-between gap-2">
                        <span className="flex items-center gap-2 text-content-primary font-medium min-w-0">
                          {hasProfileCompleted ? (
                            <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400 shrink-0" />
                          ) : (
                            <Clock className="h-4 w-4 text-blue-600 dark:text-blue-400 shrink-0" />
                          )}
                          <span>Institutional Information</span>
                        </span>
                        <span
                          className={`font-medium shrink-0 ${hasProfileCompleted
                            ? 'text-emerald-600 dark:text-emerald-400'
                            : 'text-blue-600 dark:text-blue-400'
                            }`}
                        >
                          {hasProfileCompleted ? 'Completed' : 'In Progress'}
                        </span>
                      </div>

                      <div className="flex items-center justify-between gap-2">
                        <span className="flex items-center gap-2 text-content-primary font-medium min-w-0">
                          {docsComplete ? (
                            <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400 shrink-0" />
                          ) : (
                            <Clock className="h-4 w-4 text-blue-600 dark:text-blue-400 shrink-0" />
                          )}
                          <span>Mandatory Documents ({Math.min(mandatoryDocsCount, 2)}/2)</span>
                        </span>
                        <span
                          className={`font-medium shrink-0 ${docsComplete
                            ? 'text-emerald-600 dark:text-emerald-400'
                            : 'text-blue-600 dark:text-blue-400'
                            }`}
                        >
                          {docsComplete ? 'Completed' : 'In Progress'}
                        </span>
                      </div>

                      {docReqs.hasVisibleAdditional && (
                        <div className="flex items-center justify-between gap-2">
                          <span className="flex items-center gap-2 text-content-primary font-medium min-w-0">
                            {openDocCorrectionsCount > 0 ? (
                              <Clock className="h-4 w-4 text-amber-600 dark:text-amber-400 shrink-0" />
                            ) : conditionalComplete || conditionalDocsCount > 0 ? (
                              <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400 shrink-0" />
                            ) : (
                              <Circle className="h-4 w-4 text-content-secondary/50 shrink-0" />
                            )}
                            <span>
                              Additional Documents
                              {conditionalDocsCount > 0 ? ` (${conditionalDocsCount})` : ''}
                            </span>
                          </span>
                          <span
                            className={`shrink-0 ${openDocCorrectionsCount > 0
                              ? 'inline-flex items-center px-2 py-0.5 rounded bg-amber-50 dark:bg-amber-950/60 text-amber-700 dark:text-amber-300 font-medium'
                              : conditionalComplete
                                ? 'text-emerald-600 dark:text-emerald-400 font-medium'
                                : conditionalDocsCount > 0
                                  ? 'text-emerald-600 dark:text-emerald-400 font-medium'
                                  : 'text-content-secondary'
                              }`}
                          >
                            {openDocCorrectionsCount > 0
                              ? 'Action Required'
                              : conditionalComplete
                                ? 'Completed'
                                : 'Uploaded'}
                          </span>
                        </div>
                      )}

                      <div className="flex items-center justify-between gap-2">
                        <span className="flex items-center gap-2 text-content-primary font-medium min-w-0">
                          {reviewSubmitted ? (
                            <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400 shrink-0" />
                          ) : canSubmitNow ? (
                            <Clock className="h-4 w-4 text-blue-600 dark:text-blue-400 shrink-0" />
                          ) : (
                            <Circle className="h-4 w-4 text-content-secondary/50 shrink-0" />
                          )}
                          <span>Review &amp; Submit Application</span>
                        </span>
                        <span
                          className={`shrink-0 ${reviewSubmitted
                            ? 'text-emerald-600 dark:text-emerald-400 font-medium'
                            : canSubmitNow
                              ? 'inline-flex items-center px-2 py-0.5 rounded bg-blue-50 dark:bg-blue-950/60 text-blue-700 dark:text-blue-300 font-medium'
                              : 'text-content-secondary'
                            }`}
                        >
                          {reviewSubmitted ? 'Submitted' : canSubmitNow ? 'Ready' : 'Pending'}
                        </span>
                      </div>
                    </div>
                  </div>
                </div>

                {/* Balanced 2-Column Guided Workspace */}
                <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
                  {/* Left Column: Setup Tasks (with embedded Next Action), Feedback, Corrections */}
                  <div className="lg:col-span-7 space-y-6">
                    <OnboardingChecklistCard
                      checklist={application.checklist}
                      isEmailVerified={isEmailVerified}
                      isFrozen={isFrozen}
                      isDraft={isDraft}
                      status={currentRevision.status}
                      hasProfileCompleted={hasProfileCompleted}
                      mandatoryDocsCount={mandatoryDocsCount}
                      activeDocuments={application.activeDocuments}
                      corrections={correctionRequests}
                      nextAction={nextAction}
                      onEditProfile={() => setIsEditProfileOpen(true)}
                      onOpenUploadModal={goToDocumentsWorkspace}
                      onSubmitForReview={handleOpenSubmit}
                      onScrollToDocuments={goToDocumentsWorkspace}
                      isSubmitting={isSubmittingApplication}
                      isStartingCorrection={isStartingCorrection}
                    />

                    {/* Super Admin Review Feedback */}
                    <ReviewFeedbackCard
                      feedback={application.reviewFeedback}
                      status={currentRevision.status}
                    />

                    {/* Structured Correction Tasks (A4) */}
                    <StructuredCorrectionTasksCard
                      corrections={correctionRequests}
                      explanations={correctionExplanations}
                      onExplanationChange={(id, value) =>
                        setCorrectionExplanations((prev) => ({ ...prev, [id]: value }))
                      }
                      onEditInfo={() => setIsEditProfileOpen(true)}
                      onUploadDocument={goToDocumentsWorkspace}
                      isEditable={isEditable}
                    />
                  </div>

                  {/* Right Column: Institutional Information (Summary) & Recent Activity */}
                  <div className="lg:col-span-5 space-y-6">
                    <CollegeProfileCard
                      profile={currentRevision.profile}
                      collegeCode={application.college.code}
                      isEditable={isEditable}
                      onEdit={() => setIsEditProfileOpen(true)}
                    />

                    {/* Recent Activity */}
                    <div className="rounded-2xl border border-line bg-surface p-5 sm:p-6 shadow-sm space-y-4">
                      <div className="flex items-center justify-between gap-2 pb-3 border-b border-line">
                        <div className="flex items-center gap-2.5">
                          <div className="h-8 w-8 rounded-lg bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
                            <Clock className="h-4 w-4" />
                          </div>
                          <h3 className="text-base font-semibold text-content-primary">
                            Recent Activity
                          </h3>
                        </div>
                        <button
                          type="button"
                          onClick={() => setIsHistoryDrawerOpen(true)}
                          className="text-xs font-semibold text-primary hover:text-primary-hover transition-colors"
                        >
                          View All
                        </button>
                      </div>

                      {recentActivityItems.length === 0 ? (
                        <p className="text-xs text-content-secondary py-2">
                          No recorded activity yet.
                        </p>
                      ) : (
                        <div className="relative space-y-4 pl-1">
                          {recentActivityItems.map((item, idx) => (
                            <div key={item.id} className="relative flex items-start justify-between gap-3 text-xs">
                              {idx < recentActivityItems.length - 1 && (
                                <span
                                  aria-hidden="true"
                                  className="absolute left-[9px] top-6 bottom-[-16px] w-px bg-line"
                                />
                              )}
                              <div className="flex items-start gap-3 min-w-0">
                                {item.status === 'completed' ? (
                                  <CheckCircle2 className="h-5 w-5 text-emerald-600 dark:text-emerald-400 shrink-0 bg-surface" />
                                ) : item.status === 'warning' ? (
                                  <ShieldAlert className="h-5 w-5 text-amber-600 dark:text-amber-400 shrink-0 bg-surface" />
                                ) : (
                                  <Clock className="h-5 w-5 text-blue-600 dark:text-blue-400 shrink-0 bg-surface" />
                                )}
                                <span className="font-medium text-content-primary pt-0.5 break-words">
                                  {item.label}
                                </span>
                              </div>
                              <span className="text-content-secondary shrink-0 pt-0.5 text-[11px]">
                                {item.timestamp}
                              </span>
                            </div>
                          ))}
                        </div>
                      )}
                    </div>
                  </div>
                </div>
              </div>
            )}

            {/* Edit Profile Modal (only rendered when draft is editable and not frozen) */}
            {currentRevision.profile && isEditable && !isFrozen && (
              <EditProfileModal
                isOpen={isEditProfileOpen}
                onClose={() => setIsEditProfileOpen(false)}
                profile={currentRevision.profile}
                collegeCode={application.college.code}
              />
            )}

            {/* Submit Application Confirmation Modal */}
            <SubmitApplicationModal
              isOpen={isSubmitModalOpen}
              onClose={() => setIsSubmitModalOpen(false)}
              onSubmit={handleConfirmSubmit}
              isSubmitting={isSubmittingApplication}
              versionNumber={currentRevision.versionNumber}
              checklist={application.checklist}
              error={actionError}
            />

            {/* Revision History Drawer */}
            <RevisionHistoryDrawer
              isOpen={isHistoryDrawerOpen}
              onClose={() => setIsHistoryDrawerOpen(false)}
              revisionHistory={application.revisionHistory}
            />
          </>
        )}
      </div>
    </PageContainer>
  );
};
