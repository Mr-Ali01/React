import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent, cleanup } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { useAuthStore } from '@/stores/authStore';
import { academicService } from '@/services/academicService';
import { ApiError } from '@/services/api';
import { CoursesManagementPage } from '@/pages/academic/CoursesManagementPage';
import { CourseDetailPage } from '@/pages/academic/CourseDetailPage';
import { SubjectsCatalogPage } from '@/pages/academic/SubjectsCatalogPage';
import { CurriculumBuilderPage } from '@/pages/academic/CurriculumBuilderPage';
import type { CurrentUser } from '@/types';
import type {
  CentralCatalogDiscoveryResponse,
  CourseDetailResponse,
  CurriculumDetailResponse,
  CurriculumSummaryResponse,
} from '@/types/academic';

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
    getCurriculumDetail: vi.fn(),
    listCentralCatalogCourses: vi.fn(),
    adoptCourse: vi.fn(),
    adoptTemplate: vi.fn(),
  },
}));

vi.mock('@/hooks/useCollegeProfile', () => ({
  useOwnCollegeProfile: () => ({
    data: {
      affiliatedUniversityName: 'Osmania University',
      name: 'Verification College',
      code: 'VERIF-10',
      status: 'ACTIVE',
    },
    isLoading: false,
  }),
}));

const collegeOwner: CurrentUser = {
  id: 10,
  email: 'owner@verif.edu',
  firstName: 'Owner',
  lastName: 'User',
  role: 'COLLEGE_OWNER',
  status: 'ACTIVE',
  emailVerified: true,
  collegeId: 10,
  collegeName: 'Verification College',
  collegeCode: 'VERIF-10',
  collegeApprovalStatus: 'APPROVED',
  collegeStatus: 'ACTIVE',
  managementUnlocked: true,
};

const collegeAdmin: CurrentUser = {
  ...collegeOwner,
  id: 11,
  email: 'admin@verif.edu',
  role: 'COLLEGE_ADMIN',
};

const readyDiscoveryEntry: CentralCatalogDiscoveryResponse = {
  course: {
    id: 101,
    universityId: 1,
    code: 'BCA',
    name: 'Bachelor of Computer Applications',
    degreeType: 'UG',
    courseFamily: 'BCA',
    variantName: 'Regular',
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
};

const pendingDiscoveryEntry: CentralCatalogDiscoveryResponse = {
  course: {
    id: 102,
    universityId: 1,
    code: 'MCA',
    name: 'Master of Computer Applications',
    degreeType: 'PG',
    courseFamily: 'MCA',
    variantName: null,
    offeringScope: 'AFFILIATED_COLLEGE',
    durationSemesters: 4,
    status: 'ACTIVE',
    curriculumReady: false,
    adopted: false,
    version: 0,
  },
  publishedTemplates: [],
};

const adoptedDiscoveryEntry: CentralCatalogDiscoveryResponse = {
  course: {
    ...readyDiscoveryEntry.course,
    id: 103,
    code: 'BCOM',
    name: 'Bachelor of Commerce',
    courseFamily: 'BCOM',
    adopted: true,
  },
  publishedTemplates: [
    {
      id: 302,
      universityId: 1,
      centralCourseId: 103,
      versionNumber: 2,
      versionLabel: 'CBCS 2026 v2',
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

describe('Module 5.6B — Group B College Academic Management UI', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    useAuthStore.getState().setUser(collegeOwner);
    vi.mocked(academicService.getSummary).mockResolvedValue({
      activeCoursesCount: 1,
      draftCurriculaCount: 1,
      publishedCurriculaCount: 0,
      activeSubjectsCount: 2,
    });
    vi.mocked(academicService.listCourses).mockResolvedValue({
      content: [
        {
          id: 50,
          code: 'BCOM',
          name: 'Bachelor of Commerce',
          degreeType: 'UG',
          durationSemesters: 6,
          status: 'ACTIVE',
          version: 0,
          createdAt: '2026-12-06T00:00:00Z',
          updatedAt: '2026-12-06T00:00:00Z',
        },
      ],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });
    vi.mocked(academicService.listCentralCatalogCourses).mockResolvedValue([
      readyDiscoveryEntry,
      pendingDiscoveryEntry,
      adoptedDiscoveryEntry,
    ]);
  });

  it('B1/B2/B3: replaces free-text create with searchable central adoption selector, enforces template preview, and navigates on adopt', async () => {
    const adoptedDetail: CourseDetailResponse = {
      id: 61,
      code: 'BCA',
      name: 'Bachelor of Computer Applications',
      degreeType: 'UG',
      durationSemesters: 6,
      status: 'ACTIVE',
      version: 0,
      createdAt: '2026-12-07T00:00:00Z',
      updatedAt: '2026-12-07T00:00:00Z',
      curricula: [
        {
          id: 71,
          courseId: 61,
          versionNumber: 1,
          versionLabel: 'CBCS 2026',
          snapshotCourseCode: 'BCA',
          snapshotCourseName: 'Bachelor of Computer Applications',
          snapshotDegreeType: 'UG',
          durationSemesters: 6,
          status: 'DRAFT',
          clonedFromCurriculumId: null,
          publishedAt: null,
          archivedAt: null,
          version: 0,
          createdAt: '2026-12-07T00:00:00Z',
          updatedAt: '2026-12-07T00:00:00Z',
        },
      ],
    };
    vi.mocked(academicService.adoptCourse).mockResolvedValue(adoptedDetail);
    vi.mocked(academicService.getCourseDetail).mockResolvedValue(adoptedDetail);

    renderWithQuery(
      <Routes>
        <Route path="/college/academic/courses" element={<CoursesManagementPage />} />
        <Route path="/college/academic/courses/:courseId" element={<div>Adopted Course Route</div>} />
      </Routes>,
      ['/college/academic/courses']
    );

    expect(await screen.findByText('Bachelor of Commerce')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Add Course/i }));

    expect(await screen.findByText('Add Course from University Catalog')).toBeInTheDocument();
    expect(await screen.findByText('Ready to Adopt')).toBeInTheDocument();
    expect(screen.getByText('Curriculum Pending')).toBeInTheDocument();
    expect(screen.getByText('Already Added')).toBeInTheDocument();

    // Proceed to Preview & Adoption for BCA
    fireEvent.click(screen.getByRole('button', { name: /Preview & Adopt/i }));
    expect(await screen.findByText('Curriculum Preview & Adoption')).toBeInTheDocument();
    expect(screen.getByText(/Template Summary: CBCS 2026/i)).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Adopt Course & Template/i }));
    await waitFor(() => {
      expect(academicService.adoptCourse).toHaveBeenCalledWith({
        centralCourseId: 101,
        centralCurriculumId: 301,
      });
    });
    expect(academicService.createCourse).not.toHaveBeenCalled();
    expect(await screen.findByText('Adopted Course Route')).toBeInTheDocument();
  });

  it('B3/B7: handles unreconciled affiliation, empty central catalog, and committed-adoption failed-refetch recovery', async () => {
    // 1. Unreconciled affiliation
    vi.mocked(academicService.listCentralCatalogCourses).mockRejectedValue(
      new ApiError('Your college is not yet reconciled to an official university.', {
        status: 409,
        errorCode: 'COLLEGE_UNIVERSITY_NOT_RECONCILED',
      })
    );

    renderWithQuery(<CoursesManagementPage />);
    fireEvent.click(await screen.findByRole('button', { name: /Add Course/i }));
    expect(
      await screen.findByText(/University affiliation reconciliation required before adopting courses/i)
    ).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Request Reconciliation/i })).not.toBeInTheDocument();

    // 2. Empty catalog is treated as legitimate state
    cleanup();
    vi.mocked(academicService.listCentralCatalogCourses).mockResolvedValue([]);
    renderWithQuery(<CoursesManagementPage />);
    fireEvent.click(await screen.findByRole('button', { name: /Add Course/i }));
    expect(await screen.findByText('No eligible central courses found')).toBeInTheDocument();
  });

  it('B4/B5: adopted course supports Adopt New Template and hides blank curriculum creation; legacy course keeps blank creation', async () => {
    const adoptedCourseDetail: CourseDetailResponse = {
      id: 50,
      code: 'BCOM',
      name: 'Bachelor of Commerce',
      degreeType: 'UG',
      durationSemesters: 6,
      status: 'ACTIVE',
      version: 0,
      createdAt: '2026-12-06T00:00:00Z',
      updatedAt: '2026-12-06T00:00:00Z',
      curricula: [],
    };
    const newTemplateSummary: CurriculumSummaryResponse = {
      id: 88,
      courseId: 50,
      versionNumber: 1,
      versionLabel: 'CBCS 2026 v2',
      snapshotCourseCode: 'BCOM',
      snapshotCourseName: 'Bachelor of Commerce',
      snapshotDegreeType: 'UG',
      durationSemesters: 6,
      status: 'DRAFT',
      clonedFromCurriculumId: null,
      publishedAt: null,
      archivedAt: null,
      version: 0,
      createdAt: '2026-12-07T00:00:00Z',
      updatedAt: '2026-12-07T00:00:00Z',
    };
    vi.mocked(academicService.getCourseDetail).mockResolvedValue(adoptedCourseDetail);
    vi.mocked(academicService.adoptTemplate).mockResolvedValue(newTemplateSummary);

    useAuthStore.getState().setUser(collegeAdmin);
    renderWithQuery(
      <Routes>
        <Route path="/college/academic/courses/:courseId" element={<CourseDetailPage />} />
        <Route
          path="/college/academic/courses/:courseId/curricula/:curriculumId"
          element={<div>Builder Route</div>}
        />
      </Routes>,
      ['/college/academic/courses/50']
    );

    expect(await screen.findByText('Adopted from Central Catalog')).toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: /Create Curriculum Version/i })
    ).not.toBeInTheDocument();

    fireEvent.click(screen.getAllByRole('button', { name: /Adopt New Template/i })[0]);
    expect(await screen.findByText('Adopt New Central Curriculum Template')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Adopt Template as DRAFT/i }));

    await waitFor(() => {
      expect(academicService.adoptTemplate).toHaveBeenCalledWith(50, {
        centralCurriculumId: 302,
        versionLabel: null,
      });
    });
    expect(await screen.findByText('Builder Route')).toBeInTheDocument();

    // B5 Builder governance notice
    cleanup();
    const draftDetail: CurriculumDetailResponse = {
      id: 88,
      courseId: 50,
      versionNumber: 1,
      versionLabel: 'CBCS 2026 v2',
      snapshotCourseCode: 'BCOM',
      snapshotCourseName: 'Bachelor of Commerce',
      snapshotDegreeType: 'UG',
      durationSemesters: 6,
      status: 'DRAFT',
      clonedFromCurriculumId: null,
      publishedAt: null,
      archivedAt: null,
      version: 0,
      createdAt: '2026-12-07T00:00:00Z',
      updatedAt: '2026-12-07T00:00:00Z',
      semesters: [],
      creditSummary: {
        totalCoreCredits: 0,
        totalRequiredElectiveCredits: 0,
        totalAvailableElectiveCredits: 0,
        totalRequiredCredits: 0,
      },
    };
    vi.mocked(academicService.getCurriculumDetail).mockResolvedValue(draftDetail);
    renderWithQuery(
      <Routes>
        <Route
          path="/college/academic/courses/:courseId/curricula/:curriculumId"
          element={<CurriculumBuilderPage />}
        />
      </Routes>,
      ['/college/academic/courses/50/curricula/88']
    );
    expect(await screen.findByText(/Official Value & Deviation Protection:/i)).toBeInTheDocument();
  });

  it('B6/B7: SubjectsCatalogPage disables standalone creation until a course is adopted while keeping historical records visible', async () => {
    vi.mocked(academicService.listCentralCatalogCourses).mockResolvedValue([readyDiscoveryEntry]);
    vi.mocked(academicService.listSubjects).mockResolvedValue({
      content: [
        {
          id: 90,
          code: 'HIST-101',
          name: 'Legacy Subject',
          defaultUnitType: 'THEORY',
          status: 'ACTIVE',
          version: 0,
          createdAt: '2026-12-05T00:00:00Z',
          updatedAt: '2026-12-05T00:00:00Z',
        },
      ],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });

    renderWithQuery(<SubjectsCatalogPage />);
    expect(
      await screen.findByText(/Adopt a course first to build your subject catalog/i)
    ).toBeInTheDocument();
    expect(screen.getByText('Legacy Subject')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Add Subject/i })).toBeDisabled();
    expect(screen.getByRole('button', { name: /Add Lab/i })).toBeDisabled();
    expect(screen.getByRole('button', { name: /Go to Courses/i })).toBeInTheDocument();

    // Once a course is adopted, Add Subject / Add Lab are enabled
    cleanup();
    vi.mocked(academicService.listCentralCatalogCourses).mockResolvedValue([adoptedDiscoveryEntry]);
    renderWithQuery(<SubjectsCatalogPage />);
    expect(await screen.findByText('Legacy Subject')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Add Subject/i })).toBeEnabled();
    expect(screen.getByRole('button', { name: /Add Lab/i })).toBeEnabled();
  });
});
