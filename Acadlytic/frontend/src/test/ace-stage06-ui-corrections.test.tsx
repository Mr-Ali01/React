import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent, cleanup } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { useAuthStore } from '@/stores/authStore';
import { centralAcademicService } from '@/services/centralAcademicService';
import { CentralSubjectsCatalogPage } from '@/pages/admin/academic/CentralSubjectsCatalogPage';
import { CentralCourseDetailPage } from '@/pages/admin/academic/CentralCourseDetailPage';
import { CentralCurriculumBuilderPage } from '@/pages/admin/academic/CentralCurriculumBuilderPage';
import type { CurrentUser } from '@/types';
import type { CentralCurriculumDetailResponse } from '@/types/centralAcademic';

vi.mock('@/services/centralAcademicService', () => ({
  centralAcademicService: {
    listUniversities: vi.fn(),
    listCentralSubjects: vi.fn(),
    createCentralSubject: vi.fn(),
    updateCentralSubject: vi.fn(),
    updateCentralSubjectStatus: vi.fn(),
    getCentralCourse: vi.fn(),
    listCentralCurricula: vi.fn(),
    updateCentralCourse: vi.fn(),
    createCentralCurriculum: vi.fn(),
    cloneCentralCurriculum: vi.fn(),
    deleteDraftCentralCurriculum: vi.fn(),
    getCentralCurriculumDetail: vi.fn(),
    markCentralCurriculumAsDefault: vi.fn(),
    verifyCentralCurriculum: vi.fn(),
    publishCentralCurriculum: vi.fn(),
    archiveCentralCurriculum: vi.fn(),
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

function renderRoute(ui: React.ReactElement, route: string, pathPattern: string) {
  const qc = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter initialEntries={[route]}>
        <Routes>
          <Route path={pathPattern} element={ui} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>
  );
}

describe('Stage 06 Manual Acceptance UI Corrections (ACE-UI-01..03)', () => {
  beforeEach(() => {
    cleanup();
    vi.clearAllMocks();
    useAuthStore.setState({ user: superAdmin, isAuthenticated: true, isLoading: false });
    vi.mocked(centralAcademicService.listUniversities).mockResolvedValue({
      content: [
        {
          id: 1,
          code: 'OU',
          name: 'Osmania University',
          shortName: 'OU',
          location: 'Hyderabad',
          universityType: 'STATE',
          status: 'ACTIVE',
          version: 0,
          createdAt: '2026-12-01T00:00:00Z',
          updatedAt: '2026-12-01T00:00:00Z',
        },
      ],
      page: 0,
      size: 100,
      totalElements: 1,
      totalPages: 1,
      last: true,
    });
  });

  it('ACE-UI-01: sends unitType filter to backend, resets page to 0 on tab switch, and clears filters on Reset', async () => {
    vi.mocked(centralAcademicService.listCentralSubjects).mockImplementation(async (params) => {
      if (params?.unitType === 'LAB') {
        return {
          content: [
            {
              id: 10,
              universityId: null,
              officialCode: 'CS151',
              officialName: 'Programming Lab',
              contextKey: 'MSC-CS',
              defaultUnitType: 'LAB',
              status: 'ACTIVE',
              version: 0,
            },
          ],
          page: params.page ?? 0,
          size: params.size ?? 10,
          totalElements: 79,
          totalPages: 8,
          last: false,
        };
      }
      return {
        content: [
          {
            id: 1,
            universityId: null,
            officialCode: 'CS101',
            officialName: 'Algorithms',
            contextKey: 'MSC-CS',
            defaultUnitType: params?.unitType ?? 'THEORY',
            status: 'ACTIVE',
            version: 0,
          },
        ],
        page: params?.page ?? 0,
        size: params?.size ?? 10,
        totalElements: params?.unitType ? 631 : 740,
        totalPages: params?.unitType ? 64 : 74,
        last: false,
      };
    });

    renderRoute(<CentralSubjectsCatalogPage />, '/admin/central-catalog/subjects', '/admin/central-catalog/subjects');

    await waitFor(() => {
      expect(screen.getByText(/Showing 1 of 740 central subjects/i)).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: 'Lab' }));
    await waitFor(() => {
      expect(centralAcademicService.listCentralSubjects).toHaveBeenCalledWith(
        expect.objectContaining({ unitType: 'LAB', page: 0, size: 10 })
      );
      expect(screen.getByText('Programming Lab')).toBeInTheDocument();
      expect(screen.getByText(/Showing 1 of 79 central subjects/i)).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: 'Reset' }));
    await waitFor(() => {
      expect(screen.getByText(/Showing 1 of 740 central subjects/i)).toBeInTheDocument();
    });
  });

  it('ACE-UI-02: renders Global scope and Associated Universities without University #undefined on CentralCourseDetailPage', async () => {
    vi.mocked(centralAcademicService.getCentralCourse).mockResolvedValue({
      id: 2,
      universityId: null,
      code: 'BA-EPP',
      name: 'B.A. (Economics, Political Science, Public Administration)',
      degreeType: 'UG',
      courseFamily: 'B.A.',
      variantName: 'EPP',
      offeringScope: 'AFFILIATED_COLLEGE',
      durationSemesters: 6,
      status: 'ACTIVE',
      curriculumReady: false,
      adopted: false,
      version: 0,
      universityMapped: true,
      mappedUniversityName: 'Osmania University',
    });
    vi.mocked(centralAcademicService.listCentralCurricula).mockResolvedValue([]);

    renderRoute(<CentralCourseDetailPage />, '/admin/central-catalog/courses/2', '/admin/central-catalog/courses/:courseId');

    await waitFor(() => {
      expect(screen.getByText(/Catalog Scope:/i)).toBeInTheDocument();
    });
    expect(screen.queryByText(/University #undefined/i)).not.toBeInTheDocument();
    expect(screen.getByText('Global')).toBeInTheDocument();
    expect(screen.getByText('Osmania University')).toBeInTheDocument();
    expect(screen.getByText('No Curriculum')).toBeInTheDocument();
  });

  it('ACE-UI-03: distinguishes UNVERIFIED / PLATFORM_DEFAULT reference assignments from VERIFIED_OFFICIAL Mandatory Official', async () => {
    vi.mocked(centralAcademicService.listCentralSubjects).mockResolvedValue({
      content: [],
      page: 0,
      size: 200,
      totalElements: 0,
      totalPages: 0,
      last: true,
    });

    const baseCurriculum: CentralCurriculumDetailResponse = {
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
      version: 0,
      semesters: [
        {
          id: 1,
          semesterNumber: 1,
          name: 'Semester 1',
          electiveGroups: [],
          subjects: [
            {
              id: 100,
              centralSubjectId: 10,
              officialAssignmentCode: 'CS101',
              officialSubjectCode: 'CS101',
              officialSubjectName: 'Discrete Mathematics',
              effectiveCode: 'CS101',
              unitType: 'THEORY',
              requirementType: 'CORE',
              isMandatoryOfficial: true,
              credits: 4,
              maxMarks: 100,
              passingMarks: 40,
              displayOrder: 1,
            },
          ],
        },
      ],
    };

    vi.mocked(centralAcademicService.getCentralCurriculumDetail).mockResolvedValue(baseCurriculum);
    renderRoute(<CentralCurriculumBuilderPage />, '/admin/central-catalog/curricula/1', '/admin/central-catalog/curricula/:curriculumId');

    await waitFor(() => {
      expect(screen.getByText('Mandatory Core (Unverified Draft)')).toBeInTheDocument();
    });
    expect(screen.queryByText('Mandatory Official')).not.toBeInTheDocument();
  });
});
