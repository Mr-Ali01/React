import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent, cleanup } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { useAuthStore } from '@/stores/authStore';
import { centralAcademicService } from '@/services/centralAcademicService';
import { academicService } from '@/services/academicService';
import { ApiError } from '@/services/api';
import { CentralCurriculumBuilderPage } from '@/pages/admin/academic/CentralCurriculumBuilderPage';
import { AdoptCourseModal } from '@/components/academic/AdoptCourseModal';
import type { CurrentUser } from '@/types';
import type { CentralCurriculumDetailResponse } from '@/types/centralAcademic';
import type { CentralCatalogDiscoveryResponse } from '@/types/academic';

vi.mock('@/services/centralAcademicService', () => ({
  centralAcademicService: {
    getCentralCurriculumDetail: vi.fn(),
    listCentralSubjects: vi.fn(),
    listUniversities: vi.fn(),
    markCentralCurriculumAsDefault: vi.fn(),
    verifyCentralCurriculum: vi.fn(),
    publishCentralCurriculum: vi.fn(),
    archiveCentralCurriculum: vi.fn(),
    cloneCentralCurriculum: vi.fn(),
    updateCentralCurriculum: vi.fn(),
    addCentralSemester: vi.fn(),
    updateCentralSemester: vi.fn(),
    deleteCentralSemester: vi.fn(),
    addCentralElectiveGroup: vi.fn(),
    updateCentralElectiveGroup: vi.fn(),
    deleteCentralElectiveGroup: vi.fn(),
    assignCentralSubject: vi.fn(),
    updateCentralAssignment: vi.fn(),
    removeCentralAssignment: vi.fn(),
  },
}));

vi.mock('@/services/academicService', () => ({
  academicService: {
    listCentralCatalogCourses: vi.fn(),
    previewCentralCurriculum: vi.fn(),
    adoptCourse: vi.fn(),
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

const superAdmin: CurrentUser = {
  id: 1,
  email: 'owner@acadlytic.com',
  firstName: 'Super',
  lastName: 'Admin',
  role: 'SUPER_ADMIN',
  status: 'ACTIVE',
  collegeId: null,
  managementUnlocked: true,
  emailVerified: true,
};

function makeCurriculum(overrides: Partial<CentralCurriculumDetailResponse> = {}): CentralCurriculumDetailResponse {
  return {
    id: 1,
    universityId: 1,
    centralCourseId: 26,
    versionNumber: 1,
    versionLabel: 'MVP-REFERENCE-1',
    schemeLabel: 'CBCS 2025-26 reference',
    academicYearRef: '2025-26',
    durationSemesters: 1,
    syllabusSourceTitle: 'M.Sc CS Syllabus',
    syllabusSourceUrl: 'https://www.osmania.ac.in/syllabus-Pg.php',
    verificationStatus: 'UNVERIFIED',
    status: 'DRAFT',
    clonedFromCentralCurriculumId: null,
    version: 0,
    semesters: [
      {
        id: 1,
        semesterNumber: 1,
        name: 'Semester 1',
        electiveGroups: [],
        subjects: [],
      },
    ],
    ...overrides,
  };
}

function renderWithQuery(ui: React.ReactElement, initialRoute = '/admin/central-catalog/curricula/1') {
  const qc = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return {
    qc,
    ...render(
      <QueryClientProvider client={qc}>
        <MemoryRouter initialEntries={[initialRoute]}>
          <Routes>
            <Route path="/admin/central-catalog/curricula/:curriculumId" element={ui} />
            <Route path="*" element={ui} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>
    ),
  };
}

describe('BD-ACE-05 University-Associated Platform Default UI', () => {
  beforeEach(() => {
    cleanup();
    vi.clearAllMocks();
    useAuthStore.setState({ user: superAdmin, isAuthenticated: true, isLoading: false });
    vi.mocked(centralAcademicService.listCentralSubjects).mockResolvedValue({
      content: [],
      page: 0,
      size: 200,
      totalElements: 0,
      totalPages: 0,
      last: true,
    });
    vi.mocked(centralAcademicService.listUniversities).mockResolvedValue({
      content: [],
      page: 0,
      size: 20,
      totalElements: 0,
      totalPages: 0,
      last: true,
    });
  });

  it('shows distinct Mark Platform Default and Verify Official for university-associated DRAFT and refreshes state on success', async () => {
    const initial = makeCurriculum({ universityId: 1, verificationStatus: 'UNVERIFIED' });
    const updated = makeCurriculum({ universityId: 1, verificationStatus: 'PLATFORM_DEFAULT', version: 1 });
    vi.mocked(centralAcademicService.getCentralCurriculumDetail)
      .mockResolvedValueOnce(initial)
      .mockResolvedValue(updated);
    vi.mocked(centralAcademicService.markCentralCurriculumAsDefault).mockResolvedValue(updated);

    renderWithQuery(<CentralCurriculumBuilderPage />);

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /Mark Platform Default/i })).toBeInTheDocument();
      expect(screen.getByRole('button', { name: /Verify Official/i })).toBeInTheDocument();
      expect(screen.getByText('Unverified')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /Mark Platform Default/i }));
    await waitFor(() => {
      expect(screen.getByText(/Acadlytic-provided reference template, not official university certification/i)).toBeInTheDocument();
    });

    const confirmButtons = screen.getAllByRole('button', { name: 'Mark Platform Default' });
    fireEvent.click(confirmButtons[confirmButtons.length - 1]);

    await waitFor(() => {
      expect(centralAcademicService.markCentralCurriculumAsDefault).toHaveBeenCalledWith(1, { expectedCurriculumVersion: 0 });
      expect(screen.getByText('Template marked as PLATFORM_DEFAULT.')).toBeInTheDocument();
      expect(screen.getByText('Platform Default')).toBeInTheDocument();
    });
  });

  it('hides Verify Official for global templates and surfaces mutation errors on failure', async () => {
    vi.mocked(centralAcademicService.getCentralCurriculumDetail).mockResolvedValue(
      makeCurriculum({ universityId: null, verificationStatus: 'UNVERIFIED' })
    );
    vi.mocked(centralAcademicService.markCentralCurriculumAsDefault).mockRejectedValue(
      new ApiError('Version conflict', { status: 409, errorCode: 'STALE_CENTRAL_CURRICULUM_VERSION' })
    );

    renderWithQuery(<CentralCurriculumBuilderPage />);

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /Mark Platform Default/i })).toBeInTheDocument();
    });
    expect(screen.queryByRole('button', { name: /Verify Official/i })).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Mark Platform Default/i }));
    const confirmButtons = screen.getAllByRole('button', { name: 'Mark Platform Default' });
    fireEvent.click(confirmButtons[confirmButtons.length - 1]);

    await waitFor(() => {
      expect(screen.getByText(/modified elsewhere|Version conflict/i)).toBeInTheDocument();
    });
  });

  it('represents published university-associated PLATFORM_DEFAULT accurately in AdoptCourseModal', async () => {
    useAuthStore.setState({
      user: {
        id: 2,
        email: 'owner@college.edu',
        firstName: 'College',
        lastName: 'Owner',
        role: 'COLLEGE_OWNER',
        status: 'ACTIVE',
        collegeId: 10,
        managementUnlocked: true,
        emailVerified: true,
      },
      isAuthenticated: true,
      isLoading: false,
    });
    const entry: CentralCatalogDiscoveryResponse = {
      course: {
        id: 26,
        universityId: null,
        code: 'MSC-CS',
        name: 'Master of Science (Computer Science)',
        degreeType: 'PG',
        courseFamily: 'M.SC.',
        variantName: 'Computer Science',
        offeringScope: 'AFFILIATED_COLLEGE',
        durationSemesters: 4,
        status: 'ACTIVE',
        curriculumReady: true,
        adopted: false,
        version: 0,
        universityMapped: true,
      },
      publishedTemplates: [
        {
          id: 1,
          universityId: 1,
          centralCourseId: 26,
          versionNumber: 1,
          versionLabel: 'MVP-REFERENCE-1',
          schemeLabel: 'CBCS 2025-26 reference',
          academicYearRef: '2025-26',
          durationSemesters: 4,
          syllabusSourceTitle: 'M.Sc CS Syllabus',
          syllabusSourceUrl: 'https://www.osmania.ac.in/syllabus-Pg.php',
          verificationStatus: 'PLATFORM_DEFAULT',
          status: 'PUBLISHED',
          version: 1,
        },
      ],
    };

    vi.mocked(academicService.listCentralCatalogCourses).mockResolvedValue([entry]);
    vi.mocked(academicService.previewCentralCurriculum).mockResolvedValue(
      makeCurriculum({ status: 'PUBLISHED', verificationStatus: 'PLATFORM_DEFAULT', durationSemesters: 4 })
    );

    renderWithQuery(
      <AdoptCourseModal isOpen={true} onClose={vi.fn()} existingCourses={[]} onAdopted={vi.fn()} />,
      '/academic/courses'
    );

    await waitFor(() => {
      expect(screen.getByText(/1 eligible template/i)).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /Preview & Adopt/i }));

    await waitFor(() => {
      expect(screen.getByText('Platform Default (Reference Template)')).toBeInTheDocument();
    });
    expect(screen.queryByText('Verified Official Template')).not.toBeInTheDocument();
  });
});
