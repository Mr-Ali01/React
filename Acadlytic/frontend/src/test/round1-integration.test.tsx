import { describe, it, expect, vi, beforeEach } from 'vitest';
import { screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { renderWithProviders } from './test-utils';
import { useAuthStore } from '@/stores/authStore';
import { onboardingService } from '@/services/onboardingService';
import { reviewService } from '@/services/reviewService';
import { superAdminDashboardService } from '@/services/superAdminDashboardService';
import { SuperAdminReviewQueuePage } from '@/pages/admin/SuperAdminReviewQueuePage';
import { CollegeReviewDetailPage } from '@/pages/admin/CollegeReviewDetailPage';
import { OnboardingStatusPage } from '@/pages/OnboardingStatusPage';
import { RequiredCorrectionsPage } from '@/pages/RequiredCorrectionsPage';
import { DocumentPreviewReviewModal } from '@/components/review/DocumentPreviewReviewModal';
import { ReviewDecisionPanel } from '@/components/review/ReviewDecisionPanel';
import { ApiError } from '@/services/api';
import type {
  CollegeReviewDetailResponse,
  DocumentResponse,
  MyApplicationResponse,
} from '@/types';

vi.mock('@/services/onboardingService', () => ({
  onboardingService: {
    getMyApplication: vi.fn(),
    createCorrectionDraft: vi.fn(),
    updateDraftProfile: vi.fn(),
    uploadDocument: vi.fn(),
    deleteDocument: vi.fn(),
    submitApplication: vi.fn(),
    getDocumentPreviewUrl: vi.fn(),
    downloadDocument: vi.fn(),
  },
}));

vi.mock('@/services/reviewService', () => ({
  reviewService: {
    getReviewQueue: vi.fn(),
    getReviewDetail: vi.fn(),
    recordReviewDecision: vi.fn(),
    recordDocumentDecision: vi.fn(),
    getDocumentReviewHistory: vi.fn(),
    getDocumentPreviewBlob: vi.fn(),
    downloadReviewDocument: vi.fn(),
  },
}));

vi.mock('@/services/superAdminDashboardService', () => ({
  superAdminDashboardService: {
    getSummary: vi.fn(),
  },
}));

describe('Round 1 Consolidated Frontend Integration (G5: A1-A4 & B1-B4)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('G5.1 (B1): renders backend summary metrics, per-row readiness, and dispatches server-side filters', async () => {
    useAuthStore.setState({
      user: {
        id: 1,
        email: 'sa@acadlytic.test',
        firstName: 'Platform',
        lastName: 'Owner',
        role: 'SUPER_ADMIN',
        status: 'ACTIVE',
        emailVerified: true,
        collegeId: null,
        collegeName: null,
        collegeCode: null,
        collegeStatus: null,
        collegeApprovalStatus: null,
        managementUnlocked: false,
      },
      isAuthenticated: true,
    });

    vi.mocked(superAdminDashboardService.getSummary).mockResolvedValue({
      totalColleges: 10,
      activeColleges: 9,
      suspendedColleges: 1,
      inactiveColleges: 0,
      pendingApprovals: 5,
      pendingAdminInvitations: 2,
      actionRequiredApplications: 3,
      totalApplications: 15,
      activeAdministrators: 9,
      readyForDecisionCount: 2,
      needsDocumentReviewCount: 3,
      statusDistribution: { active: 9, suspended: 1, inactive: 0 },
    });

    vi.mocked(reviewService.getReviewQueue).mockResolvedValue({
      content: [
        {
          collegeId: 101,
          collegeCode: 'RSC-001',
          legalName: 'Riverside Science College',
          registrationId: 501,
          versionNumber: 2,
          status: 'PENDING',
          submittedForReviewAt: '2026-12-01T10:00:00Z',
          adminName: 'Vivek Singh',
          adminEmail: 'owner@rsc.edu.in',
          resubmissionCount: 1,
          actionRequiredCount: 0,
          documentCount: 2,
          acceptedDocCount: 2,
          pendingDocCount: 0,
          rejectedDocCount: 0,
          requiredDocCount: 2,
          readyForApproval: true,
        },
      ],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
      last: true,
    });

    renderWithProviders(
      <MemoryRouter>
        <SuperAdminReviewQueuePage />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getAllByText('Riverside Science College').length).toBeGreaterThanOrEqual(1);
    });

    expect(screen.getAllByText('2/2 docs').length).toBeGreaterThanOrEqual(1);
    expect(screen.getAllByText('Ready for Decision').length).toBeGreaterThanOrEqual(1);

    const statusSelect = screen.getByLabelText('Stage / Status');
    fireEvent.change(statusSelect, { target: { value: 'RESUBMITTED' } });

    await waitFor(() => {
      expect(reviewService.getReviewQueue).toHaveBeenLastCalledWith(
        expect.objectContaining({ status: 'RESUBMITTED', page: 0 })
      );
    });
  });

  it('G5.2 (B2): enables permanent Reject button when resubmissionCount >= 3', () => {
    const onOpenModal = vi.fn();
    renderWithProviders(
      <ReviewDecisionPanel
        college={{
          id: 10,
          collegeId: 10,
          code: 'C-10',
          collegeCode: 'C-10',
          name: 'Limit College',
          legalName: 'Limit College',
          approvalStatus: 'PENDING',
          status: 'PENDING_VERIFICATION',
          versionNumber: 4,
          concurrencyVersion: 7,
          resubmissionCount: 3,
          actionRequiredCount: 0,
          permanentlyRejected: false,
        }}
        documents={[]}
        onOpenModal={onOpenModal}
      />
    );

    const rejectBtn = screen.getByRole('button', { name: /reject/i });
    expect(rejectBtn).not.toBeDisabled();
    fireEvent.click(rejectBtn);
    expect(onOpenModal).toHaveBeenCalledWith('REJECT');
  });

  it('G5.3 (B3 -> B4): preserves custom reason text on checkbox toggle and prepares DOCUMENT_ISSUE in B4 without mutating document', async () => {
    const onPrepareReplacement = vi.fn();
    const onClose = vi.fn();
    const doc: DocumentResponse = {
      id: 77,
      registrationId: 501,
      documentCategory: 'AUTHORIZED_SIGNATORY_ID',
      originalFilename: 'signatory.pdf',
      mimeType: 'application/pdf',
      fileSizeBytes: 2048,
      sha256Checksum: 'abc',
      replacesDocumentId: null,
      createdAt: '2026-12-01T10:00:00Z',
      verificationStatus: 'PENDING',
      verificationProvenance: 'NOT_REVIEWED',
      version: 0,
    };

    vi.mocked(reviewService.getDocumentPreviewBlob).mockResolvedValue({
      blob: new Blob(['%PDF-1.4'], { type: 'application/pdf' }),
      contentType: 'application/pdf',
    });

    renderWithProviders(
      <DocumentPreviewReviewModal
        isOpen={true}
        onClose={onClose}
        collegeId={101}
        document={doc}
        collegeApprovalStatus="PENDING"
        totalDocuments={2}
        reviewedDocumentsCount={0}
        onPrepareReplacement={onPrepareReplacement}
      />
    );

    fireEvent.click(screen.getByText('Request Replacement'));
    const reasonBox = screen.getByLabelText(/Replacement Reason/i);
    fireEvent.change(reasonBox, { target: { value: 'Custom note.' } });
    fireEvent.click(screen.getByLabelText(/Missing seal \/ signature/i));

    expect((reasonBox as HTMLTextAreaElement).value).toContain('Custom note.');
    expect((reasonBox as HTMLTextAreaElement).value).toContain('Missing official seal');

    fireEvent.click(screen.getByRole('button', { name: /Prepare Correction/i }));
    expect(reviewService.recordDocumentDecision).not.toHaveBeenCalled();
    expect(onPrepareReplacement).toHaveBeenCalledWith(
      expect.objectContaining({
        targetType: 'DOCUMENT_ISSUE',
        targetDocumentId: 77,
        targetDocumentCategory: 'AUTHORIZED_SIGNATORY_ID',
      })
    );
  });

  it('G5.4 (B4): submits structured correctionRequests[] with optional general instructions', async () => {
    const detail: CollegeReviewDetailResponse = {
      college: {
        id: 101,
        collegeId: 101,
        code: 'RSC-001',
        collegeCode: 'RSC-001',
        name: 'Riverside Science College',
        legalName: 'Riverside Science College',
        approvalStatus: 'PENDING',
        status: 'PENDING_VERIFICATION',
        versionNumber: 1,
        concurrencyVersion: 3,
        resubmissionCount: 0,
        actionRequiredCount: 0,
        permanentlyRejected: false,
      },
      adminUser: {
        id: 11,
        fullName: 'Vivek Singh',
        email: 'owner@rsc.edu.in',
        phone: '+911234567890',
        emailVerified: true,
        registeredAt: '2026-12-01T10:00:00Z',
      },
      activeDocuments: [
        {
          id: 77,
          registrationId: 501,
          documentCategory: 'AUTHORIZED_SIGNATORY_ID',
          originalFilename: 'signatory.pdf',
          mimeType: 'application/pdf',
          fileSizeBytes: 2048,
          sha256Checksum: 'abc',
          replacesDocumentId: null,
          createdAt: '2026-12-01T10:00:00Z',
          verificationStatus: 'PENDING',
          verificationProvenance: 'NOT_REVIEWED',
          version: 0,
        },
      ],
      submittedRevision: {
        id: 501,
        versionNumber: 1,
        status: 'PENDING',
        legalName: 'Riverside Science College',
        addressLine1: '1 Main St',
        city: 'Pune',
        state: 'MH',
        country: 'India',
        postalCode: '411001',
        contactPhone: '+911234567890',
        affiliatedUniversityName: 'Pune Univ',
        submittedForReviewAt: '2026-12-01T10:00:00Z',
        isDraft: false,
      },
      submittedRevisions: [],
      reviewHistory: [],
      correctionRequests: [],
      concurrencyVersion: 3,
    };

    vi.mocked(reviewService.getReviewDetail).mockResolvedValue(detail);
    vi.mocked(reviewService.recordReviewDecision).mockResolvedValue({
      collegeId: 101,
      approvalStatus: 'ACTION_REQUIRED',
    });

    renderWithProviders(
      <MemoryRouter initialEntries={['/admin/colleges/reviews/101']}>
        <Routes>
          <Route
            path="/admin/colleges/reviews/:collegeId"
            element={<CollegeReviewDetailPage />}
          />
        </Routes>
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getAllByText('Riverside Science College').length).toBeGreaterThanOrEqual(1);
    });

    fireEvent.click(screen.getByRole('button', { name: /Request Corrections/i }));
    fireEvent.click(screen.getByRole('button', { name: /Add Information Correction/i }));

    fireEvent.change(
      screen.getByPlaceholderText(/Contact phone does not match/i),
      { target: { value: 'Legal name typo on form' } }
    );
    fireEvent.change(
      screen.getByPlaceholderText(/Update to official college landline/i),
      { target: { value: 'Match affiliation certificate' } }
    );

    fireEvent.click(screen.getByRole('button', { name: /Send Action Request/i }));

    await waitFor(() => {
      expect(reviewService.recordReviewDecision).toHaveBeenCalledWith(
        101,
        expect.objectContaining({
          action: 'REQUEST_ACTION',
          expectedVersion: 3,
          correctionRequests: [
            expect.objectContaining({
              targetType: 'INFO_ISSUE',
              reason: 'Legal name typo on form',
              instructions: 'Match affiliation certificate',
            }),
          ],
        })
      );
    });
  });

  it('G5.5 (A4): hydrates persisted draft explanations, reflects draftAddressed progress, and propagates expectedDraftVersion', async () => {
    useAuthStore.setState({
      user: {
        id: 21,
        email: 'owner@rsc.edu.in',
        firstName: 'Vivek',
        lastName: 'Singh',
        role: 'COLLEGE_OWNER',
        status: 'ACTIVE',
        emailVerified: true,
        collegeId: 101,
        collegeName: 'Riverside Science College',
        collegeCode: 'RSC-001',
        collegeStatus: 'PENDING_VERIFICATION',
        collegeApprovalStatus: 'ACTION_REQUIRED',
        managementUnlocked: false,
      },
      isAuthenticated: true,
    });

    const appResponse: MyApplicationResponse = {
      college: {
        id: 101,
        name: 'Riverside Science College',
        code: 'RSC-001',
        approvalStatus: 'ACTION_REQUIRED',
        status: 'PENDING_VERIFICATION',
      },
      currentRevision: {
        id: 502,
        versionNumber: 2,
        status: 'PENDING',
        submittedForReviewAt: null,
        isDraft: true,
        draftVersion: 4,
        profile: {
          legalName: 'Riverside Science College',
          addressLine1: '1 Main St',
          city: 'Pune',
          state: 'MH',
          country: 'India',
          postalCode: '411001',
          contactPhone: '+911234567890',
          affiliatedUniversityName: 'Pune Univ',
        },
      },
      reviewFeedback: {
        reviewNotes: null,
        rejectionReason: null,
        isPermanentRejection: false,
        reviewedAt: null,
      },
      resubmission: {
        resubmissionCount: 0,
        actionRequiredCount: 1,
        maxRejections: 3,
        maxActionRequired: 10,
      },
      checklist: {
        emailVerified: true,
        requiredDocumentsUploaded: true,
        canSubmitForReview: true,
        canStartCorrectionDraft: false,
        isFrozenInReview: false,
        requiredDocumentCount: 2,
        satisfiedRequiredDocumentCount: 2,
        openCorrectionCount: 1,
        addressedCorrectionCount: 1,
      },
      activeDocuments: [],
      revisionHistory: [],
      correctionRequests: [
        {
          id: 901,
          sourceRegistrationId: 501,
          targetType: 'INFO_ISSUE',
          targetDocumentCategory: null,
          targetDocumentId: null,
          targetSectionOrField: 'legalName',
          reason: 'Name mismatch',
          instructions: 'Clarify or update',
          clarificationAllowed: true,
          applicantExplanation: 'Persisted explanation from server',
          addressedInRevisionId: 502,
          resolvedInRevisionId: null,
          resolutionStatus: 'OPEN',
          draftAddressed: true,
          createdAt: '2026-12-01T10:00:00Z',
        },
      ],
    };

    vi.mocked(onboardingService.getMyApplication).mockResolvedValue(appResponse);
    vi.mocked(onboardingService.updateDraftProfile).mockResolvedValue({
      ...appResponse.currentRevision,
      draftVersion: 5,
    });
    vi.mocked(onboardingService.submitApplication).mockResolvedValue({
      registrationId: 502,
      versionNumber: 2,
      status: 'PENDING',
      submittedForReviewAt: '2026-12-02T10:00:00Z',
      message: 'Resubmitted',
    });

    renderWithProviders(
      <MemoryRouter>
        <RequiredCorrectionsPage />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(
        screen.getByDisplayValue('Persisted explanation from server')
      ).toBeInTheDocument();
    });

    expect(screen.getByText('100%')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Save Draft Explanations/i }));
    await waitFor(() => {
      expect(onboardingService.updateDraftProfile).toHaveBeenCalledWith(
        expect.objectContaining({
          expectedDraftVersion: 4,
          correctionExplanations: { 901: 'Persisted explanation from server' },
        })
      );
    });

    fireEvent.click(screen.getByRole('button', { name: /Resubmit for Review/i }));
    fireEvent.click(screen.getByRole('button', { name: /Confirm & Submit/i }));
    await waitFor(() => {
      expect(onboardingService.submitApplication).toHaveBeenCalledWith(
        expect.objectContaining({
          expectedDraftVersion: 4,
          correctionExplanations: { 901: 'Persisted explanation from server' },
        })
      );
    });
  });

  it('G5.6 (DEF-R1-02): OnboardingStatusPage maintains consistent React hook order across loading, loaded, error/refetch, and restricted states', async () => {
    useAuthStore.setState({
      user: {
        id: 21,
        email: 'owner@riverside.edu',
        role: 'COLLEGE_OWNER',
        emailVerified: true,
        collegeApprovalStatus: 'DRAFT',
        collegeStatus: 'PENDING',
        managementUnlocked: false,
      } as never,
    });

    const loadedApp: MyApplicationResponse = {
      college: {
        id: 101,
        name: 'Riverside Science College',
        code: 'RSC-001',
        approvalStatus: 'PENDING',
        status: 'PENDING_VERIFICATION',
      },
      resubmission: {
        resubmissionCount: 0,
        actionRequiredCount: 0,
        maxRejections: 3,
        maxActionRequired: 10,
      },
      reviewFeedback: {
        reviewNotes: null,
        rejectionReason: null,
        isPermanentRejection: false,
        reviewedAt: null,
      },
      currentRevision: {
        id: 501,
        versionNumber: 1,
        status: 'PENDING',
        profile: {
          legalName: 'Riverside Science College',
          addressLine1: '1 Main St',
          city: 'Pune',
          state: 'MH',
          country: 'India',
          postalCode: '411001',
          contactPhone: '+911234567890',
          affiliatedUniversityName: 'Pune Univ',
        },
        isDraft: true,
        draftVersion: 0,
      },
      checklist: {
        emailVerified: true,
        requiredDocumentsUploaded: true,
        canSubmitForReview: true,
        canStartCorrectionDraft: false,
        isFrozenInReview: false,
      },
      activeDocuments: [],
      revisionHistory: [],
      correctionRequests: [],
    };

    // 1. Start in loading state
    let resolvePending!: (val: MyApplicationResponse) => void;
    vi.mocked(onboardingService.getMyApplication).mockImplementationOnce(
      () => new Promise<MyApplicationResponse>((resolve) => { resolvePending = resolve; })
    );

    const view = renderWithProviders(
      <MemoryRouter>
        <OnboardingStatusPage section="overview" />
      </MemoryRouter>
    );

    // 2. Transition Loading -> Loaded (triggers recentActivityItems useMemo with data)
    resolvePending(loadedApp);
    await waitFor(() => {
      expect(screen.getAllByText('Riverside Science College').length).toBeGreaterThanOrEqual(1);
    });

    // 3. Transition Loaded (overview) -> Loaded (status section) -> Error (REGISTRATION_PERMANENTLY_REJECTED)
    view.rerender(
      <MemoryRouter>
        <OnboardingStatusPage section="status" />
      </MemoryRouter>
    );
    await waitFor(() => {
      expect(screen.getByText('Institutional Onboarding Workspace')).toBeInTheDocument();
    });

    view.unmount();
    vi.mocked(onboardingService.getMyApplication).mockRejectedValueOnce(
      new ApiError('Permanently rejected', { status: 403, errorCode: 'REGISTRATION_PERMANENTLY_REJECTED' })
    );
    const permView = renderWithProviders(
      <MemoryRouter>
        <OnboardingStatusPage section="overview" />
      </MemoryRouter>
    );
    await waitFor(() => {
      expect(screen.getByText(/Registration Application Permanently Rejected/i)).toBeInTheDocument();
    });

    // 4. Mount fresh instance directly in Error -> Refetch -> Loaded transitions
    permView.unmount();
    vi.mocked(onboardingService.getMyApplication).mockRejectedValue(
      new ApiError('Temporary failure', { status: 500, errorCode: 'INTERNAL_ERROR' })
    );

    renderWithProviders(
      <MemoryRouter>
        <OnboardingStatusPage section="overview" />
      </MemoryRouter>
    );

    await waitFor(
      () => {
        expect(screen.getByRole('button', { name: /Retry Request/i })).toBeInTheDocument();
      },
      { timeout: 3500 }
    );
    vi.mocked(onboardingService.getMyApplication).mockResolvedValueOnce(loadedApp);
    fireEvent.click(screen.getByRole('button', { name: /Retry Request/i }));
    await waitFor(() => {
      expect(screen.getAllByText('Riverside Science College').length).toBeGreaterThanOrEqual(1);
    });
  });

  it('G5.7 (Minor UI #5 & #6): DocumentPreviewReviewModal prevents duplicate confirmation and enforces 1000-char limits', async () => {
    const doc: DocumentResponse = {
      id: 88,
      registrationId: 501,
      documentCategory: 'AUTHORIZED_SIGNATORY_ID',
      originalFilename: 'signatory_v0.pdf',
      mimeType: 'application/pdf',
      fileSizeBytes: 2048,
      sha256Checksum: 'def456',
      replacesDocumentId: null,
      createdAt: '2026-12-01T10:00:00Z',
      verificationStatus: 'PENDING',
      verificationProvenance: 'NOT_REVIEWED',
      version: 0,
    };

    vi.mocked(reviewService.getDocumentPreviewBlob).mockResolvedValue({
      blob: new Blob(['%PDF-1.4'], { type: 'application/pdf' }),
      contentType: 'application/pdf',
    });
    vi.mocked(reviewService.recordDocumentDecision)
      .mockResolvedValueOnce({
        documentId: 88,
        verificationStatus: 'ACCEPTED',
        verificationProvenance: 'DIRECT_REVIEW',
        version: 1,
      } as never)
      .mockResolvedValueOnce({
        documentId: 88,
        verificationStatus: 'REJECTED',
        verificationProvenance: 'DIRECT_REVIEW',
        version: 2,
      } as never);

    renderWithProviders(
      <DocumentPreviewReviewModal
        isOpen={true}
        onClose={vi.fn()}
        collegeId={101}
        collegeApprovalStatus="PENDING"
        document={doc}
      />
    );

    // 1. Select Accept Document and confirm
    fireEvent.click(screen.getByText('Accept Document'));
    const confirmAcceptBtn = screen.getByRole('button', { name: /Confirm Accept/i });
    fireEvent.click(confirmAcceptBtn);

    await waitFor(() => {
      expect(reviewService.recordDocumentDecision).toHaveBeenCalledTimes(1);
      expect(reviewService.recordDocumentDecision).toHaveBeenCalledWith(101, 88, {
        action: 'ACCEPT',
        expectedDocumentVersion: 0,
      });
    });

    // 2. After success, action selection resets so Save Review is disabled (prevents duplicate confirmation)
    await waitFor(() => {
      expect(screen.getByRole('button', { name: /Save Review/i })).toBeDisabled();
    });

    // 3. Deliberate subsequent decision (Reject Document) shows 1000-char limits and uses updated documentVersion 1
    fireEvent.click(screen.getByText('Reject Document'));
    expect(screen.getByText(/10–1000 chars/i)).toBeInTheDocument();
    expect(screen.getAllByText(/0 \/ 1000/).length).toBeGreaterThanOrEqual(1);

    fireEvent.change(
      screen.getByPlaceholderText(/Explain clearly why this document is rejected/i),
      { target: { value: 'Blurry scan needs clear re-upload.' } }
    );
    fireEvent.click(screen.getByRole('button', { name: /Confirm Reject/i }));

    await waitFor(() => {
      expect(reviewService.recordDocumentDecision).toHaveBeenCalledTimes(2);
      expect(reviewService.recordDocumentDecision).toHaveBeenLastCalledWith(101, 88, {
        action: 'REJECT',
        expectedDocumentVersion: 1,
        rejectionReason: 'Blurry scan needs clear re-upload.',
        notes: null,
      });
    });
  });

  it('G5.8 (DEF-MV-03): RequiredCorrectionsPage passes targetDocumentId as replacesDocumentId for omitted rejected document and shows Addressed badge', async () => {
    useAuthStore.setState({
      user: {
        id: 21,
        email: 'owner@def01.edu',
        role: 'COLLEGE_OWNER',
        emailVerified: true,
        collegeApprovalStatus: 'ACTION_REQUIRED',
        collegeStatus: 'PENDING_VERIFICATION',
        managementUnlocked: false,
      } as never,
    });

    const app: MyApplicationResponse = {
      college: {
        id: 5,
        name: 'DEF01 Test College',
        code: 'DEF01-TEST-001',
        approvalStatus: 'ACTION_REQUIRED',
        status: 'PENDING_VERIFICATION',
      },
      currentRevision: {
        id: 15,
        versionNumber: 2,
        status: 'PENDING',
        submittedForReviewAt: null,
        isDraft: true,
        draftVersion: 9,
        profile: {
          legalName: 'DEF01 Test College',
          addressLine1: '1 Main St',
          city: 'Pune',
          state: 'MH',
          country: 'India',
          postalCode: '411001',
          contactPhone: '+911234567890',
          affiliatedUniversityName: 'Updated Univ',
        },
      },
      reviewFeedback: {
        reviewNotes: null,
        rejectionReason: null,
        isPermanentRejection: false,
        reviewedAt: '2026-11-27T10:15:39Z',
      },
      resubmission: {
        resubmissionCount: 0,
        actionRequiredCount: 0,
        maxRejections: 3,
        maxActionRequired: 10,
      },
      checklist: {
        emailVerified: true,
        requiredDocumentsUploaded: true,
        canSubmitForReview: false,
        canStartCorrectionDraft: false,
        isFrozenInReview: false,
        requiredDocumentCount: 2,
        satisfiedRequiredDocumentCount: 2,
        openCorrectionCount: 2,
        addressedCorrectionCount: 1,
      },
      activeDocuments: [],
      revisionHistory: [],
      correctionRequests: [
        {
          id: 1,
          sourceRegistrationId: 6,
          targetType: 'INFO_ISSUE',
          targetDocumentCategory: null,
          targetDocumentId: null,
          targetSectionOrField: 'affiliatedUniversityName',
          reason: 'University mismatch',
          instructions: 'Update affiliated university',
          clarificationAllowed: false,
          applicantExplanation: null,
          addressedInRevisionId: null,
          resolvedInRevisionId: null,
          resolutionStatus: 'OPEN',
          draftAddressed: true,
          createdAt: '2026-11-27T10:15:39Z',
        },
        {
          id: 2,
          sourceRegistrationId: 6,
          targetType: 'DOCUMENT_ISSUE',
          targetDocumentCategory: 'INSTITUTION_REGISTRATION_PROOF',
          targetDocumentId: 19,
          targetSectionOrField: null,
          reason: 'Wrong image uploaded',
          instructions: 'Upload valid registration proof',
          clarificationAllowed: false,
          applicantExplanation: null,
          addressedInRevisionId: null,
          resolvedInRevisionId: null,
          resolutionStatus: 'OPEN',
          draftAddressed: false,
          createdAt: '2026-11-27T10:15:39Z',
        },
      ],
    };

    vi.mocked(onboardingService.getMyApplication).mockResolvedValue(app);
    vi.mocked(onboardingService.uploadDocument).mockResolvedValue({
      id: 54,
      registrationId: 15,
      documentCategory: 'INSTITUTION_REGISTRATION_PROOF',
      originalFilename: 'proof.png',
      mimeType: 'image/png',
      fileSizeBytes: 1024,
      sha256Checksum: 'abc',
      replacesDocumentId: 19,
      createdAt: '2026-12-02T16:40:00Z',
      verificationStatus: 'PENDING',
      verificationProvenance: 'NOT_REVIEWED',
      version: 0,
    });

    renderWithProviders(
      <MemoryRouter>
        <RequiredCorrectionsPage />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('Addressed')).toBeInTheDocument();
      expect(screen.getByText('Open')).toBeInTheDocument();
    });

    fireEvent.click(
      screen.getByRole('button', { name: /Upload Institution Registration Proof/i })
    );

    const pngBytes = new Uint8Array([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]);
    const file = new File([pngBytes], 'proof.png', { type: 'image/png' });
    Object.defineProperty(file, 'slice', {
      value: () => ({ arrayBuffer: async () => pngBytes.buffer }),
    });
    const fileInput = document.querySelector('input[type="file"]') as HTMLInputElement;
    fireEvent.change(fileInput, { target: { files: [file] } });

    await waitFor(() => {
      expect(screen.getByText('proof.png')).toBeInTheDocument();
    });

    const uploadBtn = screen.getByRole('button', { name: /^Upload Document$/i });
    fireEvent.click(uploadBtn);

    await waitFor(() => {
      expect(onboardingService.uploadDocument).toHaveBeenCalledWith(
        file,
        'INSTITUTION_REGISTRATION_PROOF',
        19,
        9
      );
    });
  });
});
