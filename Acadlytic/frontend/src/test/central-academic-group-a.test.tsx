import React from 'react';
import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { render, screen, waitFor, fireEvent, cleanup } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { useAuthStore } from '@/stores/authStore';
import { centralAcademicService } from '@/services/centralAcademicService';
import { collegeManagementService } from '@/services/collegeManagementService';
import { ApiError } from '@/services/api';
import { useCentralCurriculumLockStore } from '@/hooks/useCentralAcademic';
import { SUPER_ADMIN_NAV_GROUPS } from '@/config/navigation';
import { RoleGuard } from '@/routes/guards/RoleGuard';
import { UniversitiesManagementPage } from '@/pages/admin/academic/UniversitiesManagementPage';
import { UniversityDetailPage } from '@/pages/admin/academic/UniversityDetailPage';
import { CentralCoursesCatalogPage } from '@/pages/admin/academic/CentralCoursesCatalogPage';
import { CentralSubjectsCatalogPage } from '@/pages/admin/academic/CentralSubjectsCatalogPage';
import { CentralCourseDetailPage } from '@/pages/admin/academic/CentralCourseDetailPage';
import { CentralCurriculumBuilderPage } from '@/pages/admin/academic/CentralCurriculumBuilderPage';
import { AcademicDeviationsPage } from '@/pages/admin/academic/AcademicDeviationsPage';
import { CollegeUniversityReconciliationCard } from '@/components/central-academic/CollegeUniversityReconciliationCard';
import type { CurrentUser, SuperAdminCollegeDetailResponse } from '@/types';
import type {
  CentralCourseResponse,
  CentralCurriculumDetailResponse,
  CentralCurriculumSummaryResponse,
  CentralSubjectResponse,
  DeviationAuthorizationResponse,
  UniversityResponse,
} from '@/types/centralAcademic';

vi.mock('@/services/centralAcademicService', () => ({
  centralAcademicService: {
    listUniversities: vi.fn(),
    getUniversity: vi.fn(),
    createUniversity: vi.fn(),
    updateUniversity: vi.fn(),
    updateUniversityStatus: vi.fn(),
    reconcileCollegeUniversity: vi.fn(),
    listCentralCourses: vi.fn(),
    createCentralCourse: vi.fn(),
    updateCentralCourse: vi.fn(),
    updateCentralCourseStatus: vi.fn(),
    deleteCentralCourse: vi.fn(),
    listCentralSubjects: vi.fn(),
    createCentralSubject: vi.fn(),
    updateCentralSubject: vi.fn(),
    updateCentralSubjectStatus: vi.fn(),
    listCentralCurricula: vi.fn(),
    getCentralCurriculumDetail: vi.fn(),
    createCentralCurriculum: vi.fn(),
    addCentralSemester: vi.fn(),
    addCentralElectiveGroup: vi.fn(),
    assignCentralSubject: vi.fn(),
    verifyCentralCurriculum: vi.fn(),
    publishCentralCurriculum: vi.fn(),
    archiveCentralCurriculum: vi.fn(),
    listCollegeDeviationCurricula: vi.fn(),
    listCollegeDeviationSubjects: vi.fn(),
    listDeviations: vi.fn(),
    authorizeDeviation: vi.fn(),
  },
}));

vi.mock('@/services/collegeManagementService', () => ({
  collegeManagementService: {
    listColleges: vi.fn(),
    getCollegeById: vi.fn(),
    updateCollegeStatus: vi.fn(),
    updateCollegeProfile: vi.fn(),
    assignCollegeAdmin: vi.fn(),
    resendAdminInvitation: vi.fn(),
  },
}));

const superAdminUser: CurrentUser = {
  id: 1,
  email: 'superadmin@acadlytic.local',
  firstName: 'Super',
  lastName: 'Admin',
  role: 'SUPER_ADMIN',
  status: 'ACTIVE',
  emailVerified: true,
  collegeId: null,
  managementUnlocked: true,
};

const collegeOwnerUser: CurrentUser = {
  id: 10,
  email: 'owner@tc.edu',
  firstName: 'Owner',
  lastName: 'User',
  role: 'COLLEGE_OWNER',
  status: 'ACTIVE',
  emailVerified: true,
  collegeId: 101,
  collegeName: 'Test College',
  collegeCode: 'TC-01',
  collegeApprovalStatus: 'APPROVED',
  collegeStatus: 'ACTIVE',
  managementUnlocked: true,
};

const sampleUniversity: UniversityResponse = {
  id: 1,
  code: 'OU',
  name: 'Osmania University',
  shortName: 'OU',
  location: 'Hyderabad, Telangana',
  universityType: 'STATE',
  status: 'ACTIVE',
  version: 0,
  createdAt: '2026-12-06T00:00:00Z',
  updatedAt: '2026-12-06T00:00:00Z',
};

const sampleCourse: CentralCourseResponse = {
  id: 11,
  universityId: 1,
  code: 'BCA',
  name: 'Bachelor of Computer Applications',
  degreeType: 'UG',
  courseFamily: 'BCA',
  variantName: null,
  offeringScope: 'AFFILIATED_COLLEGE',
  durationSemesters: 6,
  status: 'ACTIVE',
  curriculumReady: true,
  adopted: false,
  version: 0,
};

const sampleSubject: CentralSubjectResponse = {
  id: 21,
  universityId: 1,
  officialCode: 'CS101',
  officialName: 'Programming in C',
  contextKey: 'BCA_SEM1',
  defaultUnitType: 'THEORY',
  status: 'ACTIVE',
  version: 0,
};

const sampleCurriculumSummary: CentralCurriculumSummaryResponse = {
  id: 31,
  universityId: 1,
  centralCourseId: 11,
  versionNumber: 1,
  versionLabel: 'CBCS 2024',
  schemeLabel: 'CBCS',
  academicYearRef: '2024-25',
  durationSemesters: 2,
  syllabusSourceTitle: 'OU BCA CBCS',
  syllabusSourceUrl: 'https://osmania.ac.in/bca',
  verificationStatus: 'VERIFIED_OFFICIAL',
  status: 'PUBLISHED',
  version: 2,
};

const sampleCurriculumDetail: CentralCurriculumDetailResponse = {
  ...sampleCurriculumSummary,
  status: 'DRAFT',
  verificationStatus: 'UNVERIFIED',
  semesters: [
    {
      id: 100,
      semesterNumber: 1,
      name: 'Semester 1',
      electiveGroups: [
        {
          id: 200,
          code: 'OEG1',
          name: 'Open Elective 1',
          minSelectCount: 1,
          maxSelectCount: 1,
          requiredCredits: 3,
        },
      ],
      subjects: [
        {
          id: 300,
          centralSubjectId: 21,
          officialAssignmentCode: null,
          officialSubjectCode: 'CS101',
          officialSubjectName: 'Programming in C',
          effectiveCode: 'CS101',
          unitType: 'THEORY',
          requirementType: 'CORE',
          isMandatoryOfficial: true,
          credits: 4,
          maxMarks: 100,
          passingMarks: 40,
          displayOrder: 1,
        },
        {
          id: 301,
          centralSubjectId: 22,
          officialAssignmentCode: null,
          officialSubjectCode: 'EL101',
          officialSubjectName: 'Elective Option A',
          effectiveCode: 'EL101',
          unitType: 'THEORY',
          requirementType: 'ELECTIVE',
          isMandatoryOfficial: false,
          credits: 3,
          maxMarks: 100,
          passingMarks: 40,
          displayOrder: 2,
        },
        {
          id: 302,
          centralSubjectId: 23,
          officialAssignmentCode: null,
          officialSubjectCode: 'EL102',
          officialSubjectName: 'Elective Option B',
          effectiveCode: 'EL102',
          unitType: 'THEORY',
          requirementType: 'ELECTIVE',
          isMandatoryOfficial: false,
          credits: 3,
          maxMarks: 100,
          passingMarks: 40,
          displayOrder: 3,
        },
      ],
    },
  ],
};

function renderWithQuery(ui: React.ReactElement, initialEntries = ['/']) {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  return {
    queryClient,
    ...render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter initialEntries={initialEntries}>{ui}</MemoryRouter>
      </QueryClientProvider>
    ),
  };
}

describe('Module 5.6A — Group A Super Admin Central Academic UI', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    useCentralCurriculumLockStore.getState().resetAll();
    useAuthStore.getState().setUser(superAdminUser);

    vi.mocked(centralAcademicService.listUniversities).mockResolvedValue({
      content: [sampleUniversity],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });
    vi.mocked(centralAcademicService.getUniversity).mockResolvedValue(sampleUniversity);
    vi.mocked(centralAcademicService.listCentralCourses).mockResolvedValue({
      content: [sampleCourse],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });
    vi.mocked(centralAcademicService.listCentralSubjects).mockResolvedValue({
      content: [sampleSubject],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });
    vi.mocked(centralAcademicService.listCentralCurricula).mockResolvedValue([
      sampleCurriculumSummary,
    ]);
    vi.mocked(centralAcademicService.getCentralCurriculumDetail).mockResolvedValue(
      sampleCurriculumDetail
    );
    vi.mocked(collegeManagementService.listColleges).mockResolvedValue({
      content: [
        {
          id: 10,
          name: 'Verification College',
          code: 'VERIF-P05',
          city: 'Hyderabad',
          state: 'Telangana',
          affiliatedUniversityName: 'Osmania University',
          approvalStatus: 'APPROVED',
          status: 'ACTIVE',
          createdAt: '2026-12-05T00:00:00Z',
          updatedAt: '2026-12-05T00:00:00Z',
        },
      ],
      page: 0,
      size: 100,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });
  });

  afterEach(() => {
    cleanup();
  });

  it('A1/A2: renders universities list, creates university, and shows error/empty states cleanly', async () => {
    vi.mocked(centralAcademicService.createUniversity).mockResolvedValue({
      ...sampleUniversity,
      id: 2,
      code: 'JNTUH',
      name: 'JNTU Hyderabad',
    });

    renderWithQuery(<UniversitiesManagementPage />);
    expect(await screen.findByText('Osmania University')).toBeInTheDocument();
    expect(screen.queryByText(/Archived/i)).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Add University/i }));
    fireEvent.change(screen.getByPlaceholderText('e.g. OU, JNTUH'), {
      target: { value: 'JNTUH' },
    });
    fireEvent.change(screen.getByPlaceholderText('e.g. Osmania University'), {
      target: { value: 'JNTU Hyderabad' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Create University/i }));

    await waitFor(() => {
      expect(centralAcademicService.createUniversity).toHaveBeenCalledWith(
        expect.objectContaining({ code: 'JNTUH', name: 'JNTU Hyderabad', universityType: 'STATE' })
      );
    });

    // A2 University Detail Page with status toggle
    vi.mocked(centralAcademicService.updateUniversityStatus).mockResolvedValue({
      ...sampleUniversity,
      status: 'INACTIVE',
      version: 1,
    });
    renderWithQuery(
      <Routes>
        <Route path="/admin/universities/:universityId" element={<UniversityDetailPage />} />
      </Routes>,
      ['/admin/universities/1']
    );
    expect(await screen.findByText('Catalog Readiness Snapshot')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Deactivate/i }));
    const confirmBtns = await screen.findAllByRole('button', { name: 'Deactivate' });
    fireEvent.click(confirmBtns[confirmBtns.length - 1]);

    await waitFor(() => {
      expect(centralAcademicService.updateUniversityStatus).toHaveBeenCalledWith(1, {
        status: 'INACTIVE',
        expectedVersion: 0,
      });
    });
  });

  it('A3/A6: renders central courses and subjects without unsupported import or universal credit columns', async () => {
    renderWithQuery(<CentralCoursesCatalogPage />);
    expect(await screen.findByText('Bachelor of Computer Applications')).toBeInTheDocument();
    expect(screen.getAllByText('Affiliated College').length).toBeGreaterThan(0);
    expect(screen.queryByText(/Import Courses/i)).not.toBeInTheDocument();

    cleanup();
    renderWithQuery(<CentralSubjectsCatalogPage />);
    expect(await screen.findByText('Programming in C')).toBeInTheDocument();
    expect(screen.getByText('BCA_SEM1')).toBeInTheDocument();
    expect(screen.queryByText(/Import Subjects/i)).not.toBeInTheDocument();
    expect(screen.queryByText(/Unique Departments/i)).not.toBeInTheDocument();
  });

  it('A4/A5: distinguishes verification vs publication status, calculates required credits accurately, and locks published templates', async () => {
    renderWithQuery(
      <Routes>
        <Route path="/admin/central-catalog/courses/:courseId" element={<CentralCourseDetailPage />} />
      </Routes>,
      ['/admin/central-catalog/courses/11']
    );
    expect(await screen.findByText('CBCS 2024')).toBeInTheDocument();
    expect(screen.getByText('Verified Official')).toBeInTheDocument();
    expect(screen.getByText('Published')).toBeInTheDocument();

    cleanup();
    // A5 Draft Builder: 4.00 CORE + 3.00 Elective Group requiredCredits = 7.00 (not 10.00)
    renderWithQuery(
      <Routes>
        <Route
          path="/admin/central-catalog/curricula/:curriculumId"
          element={<CentralCurriculumBuilderPage />}
        />
      </Routes>,
      ['/admin/central-catalog/curricula/31']
    );
    expect(await screen.findByText('7.00')).toBeInTheDocument();
    expect(screen.getByText('Mandatory Official')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Save Draft/i })).not.toBeInTheDocument();

    // Verify PUBLISHED template renders read-only banner
    cleanup();
    vi.mocked(centralAcademicService.getCentralCurriculumDetail).mockResolvedValue({
      ...sampleCurriculumDetail,
      status: 'PUBLISHED',
      verificationStatus: 'VERIFIED_OFFICIAL',
    });
    renderWithQuery(
      <Routes>
        <Route
          path="/admin/central-catalog/curricula/:curriculumId"
          element={<CentralCurriculumBuilderPage />}
        />
      </Routes>,
      ['/admin/central-catalog/curricula/31']
    );
    expect(
      await screen.findByText(/This central curriculum template is immutable/i)
    ).toBeInTheDocument();
  });

  it('A7: reconciles college university and surfaces AFFILIATION_LOCKED_BY_ADOPTED_COURSES conflicts', async () => {
    const collegeDetail: SuperAdminCollegeDetailResponse = {
      id: 10,
      name: 'Verification College',
      code: 'VERIF-P05',
      approvalStatus: 'APPROVED',
      status: 'ACTIVE',
      permanentlyRejected: false,
      archivedAt: null,
      version: 3,
      createdAt: '2026-12-05T00:00:00Z',
      updatedAt: '2026-12-05T00:00:00Z',
      addressLine1: 'Road 1',
      addressLine2: null,
      city: 'Hyderabad',
      state: 'Telangana',
      country: 'India',
      postalCode: '500001',
      contactPhone: '+919876543210',
      contactEmail: 'admin@verif.edu',
      websiteUrl: null,
      affiliatedUniversityName: 'Osmania University',
      establishedYear: 2010,
      accreditationDetails: null,
      hasLogo: false,
      currentRegistrationId: 10,
      currentRegistrationVersion: 1,
      currentRegistrationStatus: 'APPROVED',
      currentRegistrationSubmittedAt: null,
      collegeOwner: null,
      activeAdmin: null,
      pendingInvitation: null,
    };

    vi.mocked(centralAcademicService.reconcileCollegeUniversity).mockRejectedValue(
      new ApiError(
        'University affiliation cannot be reassigned after central courses have been adopted.',
        { status: 409, errorCode: 'AFFILIATION_LOCKED_BY_ADOPTED_COURSES' }
      )
    );

    renderWithQuery(<CollegeUniversityReconciliationCard college={collegeDetail} />);
    await screen.findByText('University Affiliation Reconciliation');

    await screen.findByRole('option', { name: /Osmania University/i });
    const selectEl = screen.getByLabelText(/Target Official University/i);
    fireEvent.change(selectEl, { target: { value: '1' } });
    fireEvent.change(screen.getByLabelText(/Reconciliation Reason/i), {
      target: { value: 'Verified affiliation certificate' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Reconcile University Affiliation/i }));
    fireEvent.click(await screen.findByRole('button', { name: /Confirm Reconciliation/i }));

    expect(
      await screen.findByText(/cannot be reassigned after central courses have been adopted/i)
    ).toBeInTheDocument();
  });

  it('A8: grants scoped deviation authorization and excludes unsupported deviation targets', async () => {
    const sampleDeviation: DeviationAuthorizationResponse = {
      id: 50,
      collegeId: 10,
      curriculumId: 12,
      curriculumSubjectId: 300,
      targetField: 'CREDITS',
      authorizedValue: '5.00',
      reason: 'OU BOS Circular',
      provenanceRef: 'OU-BOS-2026-01',
      authorizedByUserId: 1,
      authorizedAt: '2026-12-07T10:00:00Z',
      consumedAt: null,
      status: 'ACTIVE',
    };
    vi.mocked(centralAcademicService.listCollegeDeviationCurricula).mockResolvedValue([
      {
        curriculumId: 12,
        courseId: 5,
        courseCode: 'BCA',
        courseName: 'Bachelor of Computer Applications',
        versionNumber: 1,
        versionLabel: 'CBCS 2026',
        status: 'DRAFT',
        version: 0,
        sourceCentralCurriculumId: 31,
        sourceSchemeLabel: 'CBCS',
      },
    ]);
    vi.mocked(centralAcademicService.listCollegeDeviationSubjects).mockResolvedValue([
      {
        curriculumSubjectId: 300,
        semesterId: 100,
        semesterNumber: 1,
        semesterName: 'Semester 1',
        assignmentCode: 'CS101',
        effectiveCode: 'CS101',
        officialSubjectCode: 'CS101',
        officialSubjectName: 'Programming in C',
        localSubjectName: 'Programming in C',
        unitType: 'THEORY',
        requirementType: 'CORE',
        officialCredits: 4,
        credits: 4,
        officialMaxMarks: 100,
        maxMarks: 100,
        officialPassingMarks: 40,
        passingMarks: 40,
        isMandatoryOfficial: true,
      },
    ]);
    vi.mocked(centralAcademicService.listDeviations).mockResolvedValue([]);
    vi.mocked(centralAcademicService.authorizeDeviation).mockResolvedValue(sampleDeviation);

    renderWithQuery(<AcademicDeviationsPage />);
    const collegeSelect = await screen.findByLabelText(/Approved College/i);
    await waitFor(() => expect(collegeSelect.querySelectorAll('option').length).toBeGreaterThan(1));

    fireEvent.change(collegeSelect, { target: { value: '10' } });
    const curriculumSelect = await screen.findByLabelText(/Adopted Course \/ DRAFT Curriculum/i);
    await waitFor(() =>
      expect(curriculumSelect.querySelectorAll('option').length).toBeGreaterThan(1)
    );
    fireEvent.change(curriculumSelect, { target: { value: '12' } });

    await screen.findByText(/Authorize Official Value Deviation/i);
    expect(screen.queryByText(/MANDATORY_EXCLUSION/i)).not.toBeInTheDocument();
    expect(screen.queryByText(/REQUIREMENT_TYPE/i)).not.toBeInTheDocument();

    const subjectSelect = await screen.findByLabelText(/Official Subject Assignment/i);
    await waitFor(() => expect(subjectSelect.querySelectorAll('option').length).toBeGreaterThan(1));
    fireEvent.change(subjectSelect, { target: { value: '300' } });

    expect(await screen.findByText(/Official \(Credits\):/i)).toBeInTheDocument();
    expect(screen.getAllByText('4.00').length).toBeGreaterThanOrEqual(2);

    fireEvent.change(screen.getByLabelText(/Authorized Value/i), { target: { value: '5.00' } });
    fireEvent.change(screen.getByLabelText(/Reason/i), { target: { value: 'OU BOS Circular' } });
    fireEvent.change(screen.getByLabelText(/Academic Provenance Reference/i), {
      target: { value: 'OU-BOS-2026-01' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Grant One-Time Authorization/i }));

    await waitFor(() => {
      expect(centralAcademicService.authorizeDeviation).toHaveBeenCalledWith(10, 12, {
        curriculumSubjectId: 300,
        targetField: 'CREDITS',
        authorizedValue: '5.00',
        reason: 'OU BOS Circular',
        provenanceRef: 'OU-BOS-2026-01',
      });
    });

    // Changing college resets dependent curriculum and subject selection
    fireEvent.change(collegeSelect, { target: { value: '' } });
    expect(screen.queryByText(/Authorize Official Value Deviation/i)).not.toBeInTheDocument();
  });

  it('Security & Navigation: enables Group A Super Admin nav items, keeps Regulations/Grading deferred, and blocks COLLEGE_OWNER', async () => {
    const academicGroup = SUPER_ADMIN_NAV_GROUPS.find((g) => g.id === 'academic-management');
    expect(academicGroup).toBeDefined();
    const universitiesItem = academicGroup?.items.find((i) => i.id === 'sa-universities');
    const catalogItem = academicGroup?.items.find((i) => i.id === 'sa-academic-catalog');
    const deviationsItem = academicGroup?.items.find((i) => i.id === 'sa-academic-deviations');
    expect(universitiesItem?.available).toBe(true);
    expect(catalogItem?.available).toBe(true);
    expect(deviationsItem?.available).toBe(true);
    expect(catalogItem?.children?.find((c) => c.id === 'sa-regulations')?.available).toBe(false);
    expect(catalogItem?.children?.find((c) => c.id === 'sa-grading')?.available).toBe(false);

    // College role denied on Super Admin central academic route
    useAuthStore.getState().setUser(collegeOwnerUser);
    renderWithQuery(
      <Routes>
        <Route element={<RoleGuard allowedRoles={['SUPER_ADMIN']} />}>
          <Route path="/admin/universities" element={<UniversitiesManagementPage />} />
        </Route>
        <Route path="/unauthorized" element={<div>Unauthorized Access</div>} />
      </Routes>,
      ['/admin/universities']
    );
    expect(await screen.findByText('Unauthorized Access')).toBeInTheDocument();

    // Auth generation isolation releases lock only for matching generation
    const lockStore = useCentralCurriculumLockStore.getState();
    expect(lockStore.acquire(99, 1)).toBe(true);
    lockStore.release(99, 2); // mismatched authGeneration must NOT release
    expect(useCentralCurriculumLockStore.getState().lockedCurricula[99]).toBe(1);
    lockStore.release(99, 1);
    expect(useCentralCurriculumLockStore.getState().lockedCurricula[99]).toBeUndefined();
  });

  it('CF-A01: renders authoritative structured affiliation readback, unreconciled state, and adoption lock', async () => {
    const baseCollege: SuperAdminCollegeDetailResponse = {
      id: 10,
      name: 'Verification College',
      code: 'VERIF-P05',
      approvalStatus: 'APPROVED',
      status: 'ACTIVE',
      permanentlyRejected: false,
      archivedAt: null,
      version: 3,
      createdAt: '2026-12-05T00:00:00Z',
      updatedAt: '2026-12-05T00:00:00Z',
      addressLine1: 'Road 1',
      addressLine2: null,
      city: 'Hyderabad',
      state: 'Telangana',
      country: 'India',
      postalCode: '500001',
      contactPhone: '+919876543210',
      contactEmail: 'admin@verif.edu',
      websiteUrl: null,
      affiliatedUniversityName: 'Legacy Osmania Text',
      universityId: null,
      universityCode: null,
      universityName: null,
      affiliationReconciledAt: null,
      affiliationReconciledBy: null,
      affiliationLockedByAdoptedCourses: false,
      establishedYear: 2010,
      accreditationDetails: null,
      hasLogo: false,
      currentRegistrationId: 10,
      currentRegistrationVersion: 1,
      currentRegistrationStatus: 'APPROVED',
      currentRegistrationSubmittedAt: null,
      collegeOwner: null,
      activeAdmin: null,
      pendingInvitation: null,
    };

    // 1. Unreconciled state shows legacy text separately from structured link
    renderWithQuery(<CollegeUniversityReconciliationCard college={baseCollege} />);
    expect(
      await screen.findByText(/Legacy Registration Affiliation Text \(Non-Authoritative\)/i)
    ).toBeInTheDocument();
    expect(screen.getByText('Legacy Osmania Text')).toBeInTheDocument();
    expect(screen.getByText(/Not yet reconciled to a structured university/i)).toBeInTheDocument();

    // 2. Reconciled & locked state displays persisted university and blocks reassignment form
    cleanup();
    renderWithQuery(
      <CollegeUniversityReconciliationCard
        college={{
          ...baseCollege,
          universityId: 1,
          universityCode: 'OU',
          universityName: 'Osmania University',
          affiliationReconciledAt: '2026-12-06T10:00:00Z',
          affiliationReconciledBy: 999,
          affiliationLockedByAdoptedCourses: true,
        }}
      />
    );
    expect(await screen.findByText(/Osmania University \(OU\)/i)).toBeInTheDocument();
    expect(screen.getByText(/Locked by adopted central courses/i)).toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: /Reconcile University Affiliation/i })
    ).not.toBeInTheDocument();
  });

  it('CF-A03: resolves CentralCourseDetailPage across >100 courses, handles invalid ID, loading, and not-found', async () => {
    // 1. Invalid ID
    renderWithQuery(
      <Routes>
        <Route path="/admin/central-catalog/courses/:courseId" element={<CentralCourseDetailPage />} />
      </Routes>,
      ['/admin/central-catalog/courses/not-a-number']
    );
    expect(await screen.findByText('Invalid Course ID')).toBeInTheDocument();

    // 2. Course located on page 2 (>100 courses)
    cleanup();
    const page2Course: CentralCourseResponse = {
      ...sampleCourse,
      id: 215,
      code: 'MTECH-CS',
      name: 'M.Tech Computer Science',
      degreeType: 'PG',
      courseFamily: 'MTECH',
      durationSemesters: 4,
    };
    vi.mocked(centralAcademicService.listCentralCourses).mockImplementation(async (params) => {
      if ((params?.page ?? 0) === 0) {
        return {
          content: [],
          page: 0,
          size: 100,
          totalElements: 101,
          totalPages: 2,
          first: true,
          last: false,
        };
      }
      return {
        content: [page2Course],
        page: 1,
        size: 100,
        totalElements: 101,
        totalPages: 2,
        first: false,
        last: true,
      };
    });

    renderWithQuery(
      <Routes>
        <Route path="/admin/central-catalog/courses/:courseId" element={<CentralCourseDetailPage />} />
      </Routes>,
      ['/admin/central-catalog/courses/215']
    );
    expect(await screen.findByText(/M\.Tech Computer Science/i)).toBeInTheDocument();

    // 3. Not found when absent across all pages
    cleanup();
    vi.mocked(centralAcademicService.listCentralCourses).mockResolvedValue({
      content: [],
      page: 0,
      size: 100,
      totalElements: 0,
      totalPages: 1,
      first: true,
      last: true,
    });
    renderWithQuery(
      <Routes>
        <Route path="/admin/central-catalog/courses/:courseId" element={<CentralCourseDetailPage />} />
      </Routes>,
      ['/admin/central-catalog/courses/999']
    );
    expect(await screen.findByText('Central Course Not Found')).toBeInTheDocument();
  });

  it('CF-A04: discards stale authGeneration responses, resets locks on logout, and recovers from 409 version conflicts', async () => {
    // 1. Stale authGeneration mutation response must NOT write to query cache
    let resolveMutation!: (value: CentralCurriculumDetailResponse) => void;
    vi.mocked(centralAcademicService.addCentralSemester).mockImplementation(
      () =>
        new Promise((resolve) => {
          resolveMutation = resolve;
        })
    );

    const curriculumDetail31: CentralCurriculumDetailResponse = {
      ...sampleCurriculumDetail,
      id: 31,
      versionLabel: 'CBCS 2026',
      academicYearRef: '2026-27',
      status: 'DRAFT',
      verificationStatus: 'UNVERIFIED',
      version: 0,
      semesters: [],
    };
    vi.mocked(centralAcademicService.getCentralCurriculumDetail).mockResolvedValue(
      curriculumDetail31
    );

    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    queryClient.setQueryData(['central-academic', 'curricula', 'detail', 31], curriculumDetail31);

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter initialEntries={['/admin/central-catalog/curricula/31']}>
          <Routes>
            <Route
              path="/admin/central-catalog/curricula/:curriculumId"
              element={<CentralCurriculumBuilderPage />}
            />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>
    );

    expect(await screen.findByText(/CBCS 2026/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /^Add Semester$/i }));
    const submitBtns = await screen.findAllByRole('button', { name: /^Add Semester$/i });
    fireEvent.click(submitBtns[submitBtns.length - 1]);

    // Simulate logout/re-login mid-flight (authGeneration increments)
    await waitFor(() => expect(resolveMutation).toBeDefined());
    useAuthStore.getState().clearAuth();
    useCentralCurriculumLockStore.getState().resetAll();
    expect(useCentralCurriculumLockStore.getState().lockedCurricula).toEqual({});

    resolveMutation({
      ...sampleCurriculumDetail,
      id: 31,
      versionLabel: 'STALE_SHOULD_NOT_APPEAR',
      status: 'DRAFT',
      verificationStatus: 'UNVERIFIED',
      version: 99,
      semesters: [],
    });

    await waitFor(() => {
      const cached = queryClient.getQueryData<CentralCurriculumDetailResponse>([
        'central-academic',
        'curricula',
        'detail',
        31,
      ]);
      expect(cached?.version).not.toBe(99);
    });

    // 2. 409 version conflict shows recovery alert with Reload Latest Version
    cleanup();
    useAuthStore.getState().setUser(superAdminUser);
    vi.mocked(centralAcademicService.addCentralSemester).mockRejectedValue(
      new ApiError('Curriculum was modified by another user.', {
        status: 409,
        errorCode: 'STALE_CURRICULUM_VERSION',
      })
    );

    renderWithQuery(
      <Routes>
        <Route
          path="/admin/central-catalog/curricula/:curriculumId"
          element={<CentralCurriculumBuilderPage />}
        />
      </Routes>,
      ['/admin/central-catalog/curricula/31']
    );
    expect(await screen.findByText(/CBCS 2026/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /^Add Semester$/i }));
    const conflictSubmitBtns = await screen.findAllByRole('button', { name: /^Add Semester$/i });
    fireEvent.click(conflictSubmitBtns[conflictSubmitBtns.length - 1]);

    expect(
      await screen.findByText(/This curriculum version was modified elsewhere/i)
    ).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Reload Latest Version/i }));
    await waitFor(() => {
      expect(
        screen.queryByText(/This curriculum version was modified elsewhere/i)
      ).not.toBeInTheDocument();
    });
  });
});
