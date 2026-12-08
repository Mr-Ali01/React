import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent, cleanup } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { useAuthStore } from '@/stores/authStore';
import { academicService } from '@/services/academicService';
import { ApiError } from '@/services/api';
import { queryKeys } from '@/services/queryKeys';
import { CoursesManagementPage } from '@/pages/academic/CoursesManagementPage';
import { CourseDetailPage } from '@/pages/academic/CourseDetailPage';
import { SubjectsCatalogPage } from '@/pages/academic/SubjectsCatalogPage';
import { CollegeAdminDashboardPage } from '@/pages/dashboard/CollegeAdminDashboardPage';
import { RoleGuard } from '@/routes/guards/RoleGuard';
import { CollegeApprovalGuard } from '@/routes/guards/CollegeApprovalGuard';
import { COLLEGE_ADMIN_APPROVED_NAV_GROUPS } from '@/config/navigation';
import type { CurrentUser } from '@/types';

vi.mock('@/services/academicService', () => ({
  academicService: {
    getSummary: vi.fn(),
    listCourses: vi.fn(),
    getCourseDetail: vi.fn(),
    createCourse: vi.fn(),
    updateCourse: vi.fn(),
    updateCourseStatus: vi.fn(),
    deleteCourse: vi.fn(),
    listSubjects: vi.fn(),
    createSubject: vi.fn(),
    updateSubject: vi.fn(),
    updateSubjectStatus: vi.fn(),
    deleteSubject: vi.fn(),
    createCurriculum: vi.fn(),
    listCentralCatalogCourses: vi.fn(),
    previewCentralCurriculum: vi.fn(),
    listActiveCurriculumDeviations: vi.fn(),
    adoptCourse: vi.fn(),
    adoptTemplate: vi.fn(),
  },
}));

vi.mock('@/hooks/useCollegeProfile', () => ({
  useOwnCollegeProfile: () => ({ data: { affiliatedUniversityName: 'Osmania University', name: 'Test College', code: 'TC-01', status: 'ACTIVE' }, isLoading: false }),
}));

vi.mock('@/hooks/useOnboarding', () => ({
  useMyApplication: () => ({ data: null, isLoading: false }),
}));

const collegeOwner: CurrentUser = {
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

describe('Module 5.3 — Academic Management & Access Control', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    useAuthStore.getState().setUser(collegeOwner);
    vi.mocked(academicService.getSummary).mockResolvedValue({
      activeCoursesCount: 4,
      draftCurriculaCount: 1,
      publishedCurriculaCount: 2,
      activeSubjectsCount: 7,
    });
    vi.mocked(academicService.listCourses).mockResolvedValue({
      content: [
        {
          id: 1,
          code: 'BCA-001',
          name: 'Bachelor of Computer Applications',
          degreeType: 'UG',
          durationSemesters: 6,
          status: 'ACTIVE',
          version: 0,
          createdAt: '2026-12-01T00:00:00Z',
          updatedAt: '2026-12-01T00:00:00Z',
        },
      ],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });
    vi.mocked(academicService.listSubjects).mockResolvedValue({
      content: [
        {
          id: 50,
          code: 'CS101',
          name: 'Programming Fundamentals',
          defaultUnitType: 'THEORY',
          status: 'ACTIVE',
          version: 0,
          createdAt: '2026-12-01T00:00:00Z',
          updatedAt: '2026-12-01T00:00:00Z',
        },
      ],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });
  });

  it('enforces COLLEGE_OWNER and COLLEGE_ADMIN access and excludes SUPER_ADMIN and unapproved colleges', async () => {
    useAuthStore.getState().setUser({ ...collegeOwner, role: 'COLLEGE_ADMIN' });
    renderWithQuery(
      <Routes>
        <Route element={<RoleGuard allowedRoles={['COLLEGE_OWNER', 'COLLEGE_ADMIN']} />}>
          <Route path="/college/academic/courses" element={<CoursesManagementPage />} />
        </Route>
      </Routes>,
      ['/college/academic/courses']
    );
    await waitFor(() => {
      expect(screen.getByText('Bachelor of Computer Applications')).toBeInTheDocument();
    });
    cleanup();

    useAuthStore.getState().setUser({ ...collegeOwner, role: 'SUPER_ADMIN', collegeId: null });
    renderWithQuery(
      <Routes>
        <Route element={<RoleGuard allowedRoles={['COLLEGE_OWNER', 'COLLEGE_ADMIN']} />}>
          <Route path="/college/academic/courses" element={<CoursesManagementPage />} />
        </Route>
        <Route path="/unauthorized" element={<div>Unauthorized Page</div>} />
      </Routes>,
      ['/college/academic/courses']
    );
    expect(screen.getByText('Unauthorized Page')).toBeInTheDocument();
    cleanup();

    useAuthStore.getState().setUser({
      ...collegeOwner,
      role: 'COLLEGE_OWNER',
      collegeApprovalStatus: 'PENDING',
      managementUnlocked: false,
    });
    renderWithQuery(
      <Routes>
        <Route element={<CollegeApprovalGuard />}>
          <Route path="/college/academic/courses" element={<CoursesManagementPage />} />
        </Route>
        <Route path="/onboarding-status" element={<div>Onboarding Status</div>} />
      </Routes>,
      ['/college/academic/courses']
    );
    expect(screen.getByText('Onboarding Status')).toBeInTheDocument();
  });

  it('renders P01 Courses without removed columns and integrates real dashboard Active Courses & nav', async () => {
    renderWithQuery(<CoursesManagementPage />);

    await waitFor(() => {
      expect(screen.getByText('Bachelor of Computer Applications')).toBeInTheDocument();
    });
    expect(screen.queryByText('Curriculum Versions')).not.toBeInTheDocument();
    expect(screen.queryByText('Last Updated')).not.toBeInTheDocument();
    expect(screen.getByText('6 Semesters (3 Years)')).toBeInTheDocument();

    // Navigation config checks
    const academicGroup = COLLEGE_ADMIN_APPROVED_NAV_GROUPS.find(
      (g) => g.id === 'academic-management'
    );
    const structure = academicGroup?.items.find((i) => i.id === 'ca-academic-structure');
    expect(structure?.available).toBe(true);
    expect(structure?.children?.map((c) => c.label)).toEqual([
      'Courses',
      'Subjects & Labs',
      'Regulations',
    ]);
    expect(structure?.children?.find((c) => c.id === 'ca-regulations')?.available).toBe(false);

    // Dashboard summary integration
    cleanup();
    renderWithQuery(<CollegeAdminDashboardPage />);
    await waitFor(() => {
      expect(screen.getByText('Active Courses')).toBeInTheDocument();
      expect(screen.getByText('4')).toBeInTheDocument();
      expect(screen.getByText('Manage Courses')).toBeInTheDocument();
    });
  });

  it('renders P04 Subjects & Labs Catalog without removed columns and handles dependency errors', async () => {
    vi.mocked(academicService.deleteSubject).mockRejectedValueOnce(
      new ApiError('Subject cannot be deleted while curriculum assignments reference it.', {
        status: 409,
        errorCode: 'SUBJECT_IN_USE',
      })
    );

    renderWithQuery(<SubjectsCatalogPage />);

    await waitFor(() => {
      expect(screen.getByText('Programming Fundamentals')).toBeInTheDocument();
    });
    expect(screen.queryByText('Default Requirement')).not.toBeInTheDocument();
    expect(screen.queryByText('Usage in Curricula')).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Delete' }));
    fireEvent.click(screen.getAllByRole('button', { name: 'Delete' }).at(-1)!);

    await waitFor(() => {
      expect(
        screen.getByText('Subject cannot be deleted while curriculum assignments reference it.')
      ).toBeInTheDocument();
    });
  });

  it('renders P02 Course Details and isolates query keys by tenant collegeId', async () => {
    vi.mocked(academicService.getCourseDetail).mockResolvedValue({
      id: 1,
      code: 'BCA-001',
      name: 'Bachelor of Computer Applications',
      degreeType: 'UG',
      durationSemesters: 6,
      status: 'ACTIVE',
      version: 2,
      createdAt: '2026-12-01T00:00:00Z',
      updatedAt: '2026-12-01T00:00:00Z',
      curricula: [],
    });

    renderWithQuery(
      <Routes>
        <Route path="/college/academic/courses/:courseId" element={<CourseDetailPage />} />
      </Routes>,
      ['/college/academic/courses/1']
    );

    await waitFor(() => {
      expect(screen.getByText('Affiliated University: Osmania University')).toBeInTheDocument();
    });

    expect(queryKeys.academic.courses(101, {})).not.toEqual(queryKeys.academic.courses(202, {}));
  });

  it('prevents stale account A query or mutation responses from repopulating cache after account switch', async () => {
    vi.mocked(academicService.listCentralCatalogCourses).mockResolvedValue([
      {
        course: {
          id: 101,
          universityId: 1,
          code: 'NEW1',
          name: 'New Course',
          degreeType: 'UG',
          courseFamily: 'NEW',
          variantName: null,
          offeringScope: 'AFFILIATED_COLLEGE',
          durationSemesters: 6,
          status: 'ACTIVE',
          curriculumReady: true,
          adopted: false,
          version: 0,
        },
        publishedTemplates: [
          {
            id: 301,
            universityId: 1,
            centralCourseId: 101,
            versionNumber: 1,
            versionLabel: 'CBCS 2026',
            schemeLabel: 'CBCS',
            academicYearRef: '2026-27',
            durationSemesters: 6,
            verificationStatus: 'VERIFIED_OFFICIAL',
            status: 'PUBLISHED',
            syllabusSourceTitle: null,
            syllabusSourceUrl: null,
            version: 0,
          },
        ],
      },
    ]);
    vi.mocked(academicService.previewCentralCurriculum).mockResolvedValue({
      id: 301,
      universityId: 1,
      centralCourseId: 101,
      versionNumber: 1,
      versionLabel: 'CBCS 2026',
      schemeLabel: 'CBCS',
      academicYearRef: '2026-27',
      durationSemesters: 6,
      syllabusSourceTitle: null,
      syllabusSourceUrl: null,
      verificationStatus: 'VERIFIED_OFFICIAL',
      status: 'PUBLISHED',
      version: 0,
      semesters: [],
    });
    let resolveDelayedCourse!: (val: import('@/types/academic').CourseDetailResponse) => void;
    vi.mocked(academicService.adoptCourse).mockImplementationOnce(
      () =>
        new Promise((resolve) => {
          resolveDelayedCourse = resolve;
        })
    );

    const { queryClient } = renderWithQuery(<CoursesManagementPage />);
    await waitFor(() => {
      expect(screen.getByText('Bachelor of Computer Applications')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /Add Course/i }));
    fireEvent.click(await screen.findByRole('button', { name: /Preview & Adopt/i }));
    await waitFor(() =>
      expect(screen.getByRole('button', { name: /Adopt Course & Template/i })).toBeEnabled()
    );
    fireEvent.click(screen.getByRole('button', { name: /Adopt Course & Template/i }));

    await waitFor(() => {
      expect(academicService.adoptCourse).toHaveBeenCalledTimes(1);
    });

    // Account switches from college 101 to college 202 while adoptCourse is in flight
    useAuthStore.getState().setUser({ ...collegeOwner, id: 99, collegeId: 202 });
    queryClient.removeQueries({ queryKey: queryKeys.academic.all });

    resolveDelayedCourse({
      id: 999,
      code: 'NEW1',
      name: 'New Course',
      degreeType: 'UG',
      durationSemesters: 6,
      status: 'ACTIVE',
      version: 0,
      createdAt: '2026-12-01T00:00:00Z',
      updatedAt: '2026-12-01T00:00:00Z',
      curricula: [],
    });

    await waitFor(() => {
      expect(queryClient.getQueryData(queryKeys.academic.courseDetail(202, 999))).toBeUndefined();
      expect(queryClient.getQueryData(queryKeys.academic.courseDetail(101, 999))).toBeUndefined();
    });
  });

  it('isolates same-college role switch and same-user logout/re-login from delayed query and mutation responses (FV-01)', async () => {
    vi.mocked(academicService.listCentralCatalogCourses).mockResolvedValue([
      {
        course: {
          id: 102,
          universityId: 1,
          code: 'SAME1',
          name: 'Same College Course',
          degreeType: 'UG',
          courseFamily: 'SAME',
          variantName: null,
          offeringScope: 'AFFILIATED_COLLEGE',
          durationSemesters: 6,
          status: 'ACTIVE',
          curriculumReady: true,
          adopted: false,
          version: 0,
        },
        publishedTemplates: [
          {
            id: 302,
            universityId: 1,
            centralCourseId: 102,
            versionNumber: 1,
            versionLabel: 'CBCS 2026',
            schemeLabel: 'CBCS',
            academicYearRef: '2026-27',
            durationSemesters: 6,
            verificationStatus: 'VERIFIED_OFFICIAL',
            status: 'PUBLISHED',
            syllabusSourceTitle: null,
            syllabusSourceUrl: null,
            version: 0,
          },
        ],
      },
    ]);
    vi.mocked(academicService.previewCentralCurriculum).mockResolvedValue({
      id: 302,
      universityId: 1,
      centralCourseId: 102,
      versionNumber: 1,
      versionLabel: 'CBCS 2026',
      schemeLabel: 'CBCS',
      academicYearRef: '2026-27',
      durationSemesters: 6,
      syllabusSourceTitle: null,
      syllabusSourceUrl: null,
      verificationStatus: 'VERIFIED_OFFICIAL',
      status: 'PUBLISHED',
      version: 0,
      semesters: [],
    });
    let resolveOwnerCourse!: (val: import('@/types/academic').CourseDetailResponse) => void;
    vi.mocked(academicService.adoptCourse).mockImplementationOnce(
      () =>
        new Promise((resolve) => {
          resolveOwnerCourse = resolve;
        })
    );

    const { queryClient } = renderWithQuery(<CoursesManagementPage />);
    await waitFor(() => {
      expect(screen.getByText('Bachelor of Computer Applications')).toBeInTheDocument();
    });

    // 1. Same-college switch: COLLEGE_OWNER (id=10, collegeId=101) -> COLLEGE_ADMIN (id=20, collegeId=101)
    fireEvent.click(screen.getByRole('button', { name: /Add Course/i }));
    fireEvent.click(await screen.findByRole('button', { name: /Preview & Adopt/i }));
    await waitFor(() =>
      expect(screen.getByRole('button', { name: /Adopt Course & Template/i })).toBeEnabled()
    );
    fireEvent.click(screen.getByRole('button', { name: /Adopt Course & Template/i }));

    await waitFor(() => {
      expect(academicService.adoptCourse).toHaveBeenCalledTimes(1);
    });

    useAuthStore.getState().setUser({
      ...collegeOwner,
      id: 20,
      role: 'COLLEGE_ADMIN',
      collegeId: 101,
    });
    queryClient.removeQueries({ queryKey: queryKeys.academic.all });

    resolveOwnerCourse({
      id: 888,
      code: 'SAME1',
      name: 'Same College Course',
      degreeType: 'UG',
      durationSemesters: 6,
      status: 'ACTIVE',
      version: 0,
      createdAt: '2026-12-01T00:00:00Z',
      updatedAt: '2026-12-01T00:00:00Z',
      curricula: [],
    });

    await waitFor(() => {
      expect(queryClient.getQueryData(queryKeys.academic.courseDetail(101, 888))).toBeUndefined();
    });

    // 2. Same-user logout -> re-login with delayed listCourses response from previous session
    let resolveDelayedList!: (val: import('@/types').PageResponse<import('@/types/academic').CourseSummaryResponse>) => void;
    vi.mocked(academicService.listCourses).mockImplementationOnce(
      () =>
        new Promise((resolve) => {
          resolveDelayedList = resolve;
        })
    );
    cleanup();
    const { queryClient: qc2 } = renderWithQuery(<CoursesManagementPage />);
    await waitFor(() => {
      expect(academicService.listCourses).toHaveBeenCalled();
    });

    // Logout and re-login as the EXACT same user (id=20, COLLEGE_ADMIN, collegeId=101)
    useAuthStore.getState().clearAuth();
    qc2.clear();
    vi.mocked(academicService.listCourses).mockResolvedValueOnce({
      content: [],
      page: 0,
      size: 10,
      totalElements: 0,
      totalPages: 0,
      first: true,
      last: true,
    });
    useAuthStore.getState().setUser({
      ...collegeOwner,
      id: 20,
      role: 'COLLEGE_ADMIN',
      collegeId: 101,
    });

    resolveDelayedList({
      content: [
        {
          id: 777,
          code: 'STALE-OLD',
          name: 'Stale Prior Session Course',
          degreeType: 'UG',
          durationSemesters: 6,
          status: 'ACTIVE',
          version: 0,
          createdAt: '2026-12-01T00:00:00Z',
          updatedAt: '2026-12-01T00:00:00Z',
        },
      ],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });

    await waitFor(() => {
      expect(screen.queryByText('Stale Prior Session Course')).not.toBeInTheDocument();
    });
  });
});
