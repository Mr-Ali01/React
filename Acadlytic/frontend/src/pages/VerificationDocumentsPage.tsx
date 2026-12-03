import React, { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  ArrowLeft,
  ArrowRight,
  Ban,
  ChevronRight,
  FileCheck2,
  Home,
  Info,
  Lock,
  ShieldAlert,
} from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { LoadingSpinner } from '@/components/ui/LoadingSpinner';
import { ErrorState } from '@/components/ui/ErrorState';
import { Button } from '@/components/ui/Button';
import { Alert } from '@/components/ui/Alert';
import { ResendVerificationButton } from '@/components/verification/ResendVerificationButton';
import { SuspendedCollegeCard } from '@/components/activation/SuspendedCollegeCard';
import {
  DocumentManagementSection,
  DocumentUploadModal,
} from '@/components/onboarding';
import { useAuthStore } from '@/stores/authStore';
import {
  isApplicationFrozenInReview,
  isDraftEditable,
  useDeleteDocument,
  useMyApplication,
} from '@/hooks/useOnboarding';
import {
  CorrectionRequestDto,
  DocumentCategory,
  DocumentResponse,
} from '@/types';
import { isApiError } from '@/services/api';
import { computeDocumentRequirements } from '@/utils/documentRequirements';

export const VerificationDocumentsPage: React.FC = () => {
  const { user } = useAuthStore();
  const navigate = useNavigate();

  const [isUploadModalOpen, setIsUploadModalOpen] = useState(false);
  const [uploadCategory, setUploadCategory] = useState<DocumentCategory | null>(
    null
  );
  const [replacingDoc, setReplacingDoc] = useState<DocumentResponse | null>(null);
  const [replacingDocumentId, setReplacingDocumentId] = useState<number | null>(null);
  const [deletingDoc, setDeletingDoc] = useState<DocumentResponse | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const isApproved = user?.collegeApprovalStatus === 'APPROVED';
  const isActive = user?.collegeStatus === 'ACTIVE';
  const isUnlocked = user?.managementUnlocked === true;

  useEffect(() => {
    if (isApproved && isActive && isUnlocked) {
      navigate('/college/dashboard', { replace: true });
    }
  }, [isApproved, isActive, isUnlocked, navigate]);

  const {
    data: application,
    isLoading,
    isError,
    error,
    refetch,
  } = useMyApplication();

  const { mutate: deleteDocument } = useDeleteDocument();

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
          <div className="bg-rose-50 dark:bg-rose-950/35 border border-rose-200 dark:border-rose-800/60 text-rose-900 dark:text-rose-200 rounded-xl p-4 text-xs max-w-md mx-auto text-left space-y-1">
            <div className="font-semibold flex items-center gap-1.5">
              <ShieldAlert className="h-4 w-4 text-rose-600 dark:text-rose-400" />
              <span>Account Notice:</span>
            </div>
            <p>
              No further document uploads or correction revisions may be created for this institution.
            </p>
          </div>
        </div>
      </PageContainer>
    );
  }

  const handleOpenUpload = (
    category?: DocumentCategory,
    replaceDoc?: DocumentResponse
  ) => {
    setActionError(null);
    setReplacingDoc(replaceDoc || null);
    if (!replaceDoc && category && application?.correctionRequests) {
      const matchingIssue = application.correctionRequests.find(
        (c) =>
          c.targetType === 'DOCUMENT_ISSUE' &&
          c.targetDocumentCategory === category &&
          c.targetDocumentId != null &&
          !c.draftAddressed &&
          (c.resolutionStatus === 'OPEN' || c.resolutionStatus === 'CARRIED_FORWARD')
      );
      setReplacingDocumentId(matchingIssue?.targetDocumentId ?? null);
    } else {
      setReplacingDocumentId(null);
    }
    setUploadCategory(category || null);
    setIsUploadModalOpen(true);
  };

  const handleCloseUpload = () => {
    setIsUploadModalOpen(false);
    setReplacingDoc(null);
    setReplacingDocumentId(null);
    setUploadCategory(null);
  };

  const handleDeleteDocument = (doc: DocumentResponse) => {
    if (
      !window.confirm(
        `Are you sure you want to remove "${doc.originalFilename}"? If this document replaced a previous version, its predecessor will be restored.`
      )
    ) {
      return;
    }

    setActionError(null);
    setDeletingDoc(doc);
    deleteDocument(
      {
        documentId: doc.id,
        expectedDraftVersion: currentRevision?.draftVersion ?? 0,
      },
      {
      onError: (err: unknown) => {
        if (isApiError(err)) {
          setActionError(err.message || 'Failed to delete document.');
        } else {
          setActionError('An unexpected error occurred. Please try again.');
        }
      },
      onSettled: () => {
        setDeletingDoc(null);
      },
    });
  };

  const currentRevision = application?.currentRevision;
  const isDraft = isDraftEditable(currentRevision);
  const isEditable = isDraft;
  const isFrozen = isApplicationFrozenInReview(
    currentRevision,
    application?.checklist
  );

  const correctionRequests =
    (application as { correctionRequests?: CorrectionRequestDto[] } | undefined)
      ?.correctionRequests ?? [];

  const docReqs = computeDocumentRequirements(
    application?.activeDocuments ?? [],
    correctionRequests,
    application?.checklist
  );
  const mandatoryDocsCount = docReqs.mandatoryUploadedCount;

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
              <span>Institution Setup</span>
            </Link>
            <ChevronRight className="h-3.5 w-3.5" />
            <span className="font-semibold text-primary">
              Verification Documents
            </span>
          </nav>

          <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
            <div className="flex items-start gap-3.5">
              <div className="h-11 w-11 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
                <FileCheck2 className="h-5 w-5" />
              </div>
              <div>
                <h1 className="text-xl sm:text-2xl font-bold tracking-tight text-content-primary">
                  Verification Documents
                </h1>
                <p className="text-sm text-content-secondary mt-0.5">
                  Upload and manage the required verification documents for your institution&apos;s registration and verification.
                </p>
              </div>
            </div>
          </div>
        </div>

        {/* Document Upload Requirement Info Banner */}
        <div className="rounded-xl border border-blue-200/80 dark:border-blue-800/60 bg-blue-50/70 dark:bg-blue-950/30 px-4 py-3 flex items-start sm:items-center gap-3 text-xs sm:text-sm text-content-primary">
          <Info className="h-4 w-4 text-primary shrink-0 mt-0.5 sm:mt-0" />
          <p>
            Provide the mandatory documents and any applicable additional documents. Each file can be up to{' '}
            <span className="font-semibold">10 MB</span> (PDF, JPG, JPEG, PNG).
          </p>
        </div>

        {/* Unverified Email Warning */}
        {!isEmailVerified && (
          <Alert
            variant="warning"
            title="Action Required: Verify Your Email Address"
          >
            <div className="space-y-3">
              <p>
                A verification link was sent to your College Owner email address ({user?.email}). You must verify your email address to unlock document uploads.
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
              Your application is currently under review (Revision v{currentRevision?.versionNumber}). Submitted documents are displayed in read-only mode.
            </span>
          </div>
        )}

        {/* Action Error */}
        {actionError && (
          <Alert variant="error" title="Action Failed" className="text-xs">
            {actionError}
          </Alert>
        )}

        {/* Loading */}
        {isLoading && (
          <div className="py-24 flex flex-col items-center justify-center gap-3">
            <LoadingSpinner size="lg" />
            <p className="text-sm text-content-secondary font-medium">
              Loading verification documents...
            </p>
          </div>
        )}

        {/* Error */}
        {!isLoading && (isError || !application) && (
          <ErrorState
            title="Unable to Load Verification Documents"
            message={
              isApiError(error)
                ? error.message
                : 'Failed to retrieve your verification documents. Please try again.'
            }
            onRetry={() => refetch()}
          />
        )}

        {/* Main A2 Content */}
        {!isLoading && application && currentRevision && (
          <>
            <DocumentManagementSection
              documents={application.activeDocuments}
              isEditable={isEditable}
              isEmailVerified={isEmailVerified}
              corrections={correctionRequests}
              onUploadClick={(cat) => handleOpenUpload(cat)}
              onReplaceClick={(doc) => handleOpenUpload(doc.documentCategory, doc)}
              onDeleteClick={handleDeleteDocument}
              isDeletingId={deletingDoc?.id}
            />

            {/* Contextual Footer Navigation */}
            <div className="rounded-2xl border border-line bg-surface px-5 py-4 shadow-sm flex flex-col sm:flex-row sm:items-center justify-between gap-4">
              <div className="text-xs text-content-secondary">
                {isFrozen ? (
                  <span>Application is locked under Super Admin review.</span>
                ) : mandatoryDocsCount >= 2 ? (
                  <span className="font-medium text-emerald-600 dark:text-emerald-400">
                    Both mandatory baseline documents are uploaded.
                  </span>
                ) : (
                  <span>
                    {mandatoryDocsCount} of 2 mandatory baseline documents uploaded.
                  </span>
                )}
              </div>

              <div className="flex flex-wrap items-center gap-3">
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => navigate('/onboarding-status')}
                >
                  <ArrowLeft className="h-3.5 w-3.5 mr-1.5" />
                  Back to Onboarding &amp; Setup
                </Button>
                <Button
                  type="button"
                  variant="primary"
                  size="sm"
                  onClick={() => navigate('/onboarding-status/application-status')}
                >
                  Continue to Application Status
                  <ArrowRight className="h-3.5 w-3.5 ml-1.5" />
                </Button>
              </div>
            </div>

            <DocumentUploadModal
              isOpen={isUploadModalOpen}
              onClose={handleCloseUpload}
              existingReplacingDoc={replacingDoc}
              replacesDocumentIdOverride={replacingDocumentId}
              initialCategory={uploadCategory}
              allowedCategories={docReqs.allowedUploadCategories}
              expectedDraftVersion={currentRevision.draftVersion ?? 0}
            />
          </>
        )}
      </div>
    </PageContainer>
  );
};
