import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent, cleanup } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { useAuthStore } from '@/stores/authStore';
import { useAcademicMutationLockStore } from '@/hooks/useAcademic';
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
    previewCentralCurriculum: vi.fn(),
    listActiveCurriculumDeviations: vi.fn(),
    adoptCourse: vi.fn(),
    adoptTemplate: vi.fn(),
    updateAssignment: vi.fn(),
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
    useAcademicMutationLockStore.getState().resetAll();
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
      semesters: [
        {
          id: 401,
          semesterNumber: 1,
          name: 'Semester 1',
          electiveGroups: [
            {
              id: 501,
              code: 'EG1',
              name: 'Open Elective',
              minSelectCount: 1,
              maxSelectCount: 1,
              requiredCredits: 3,
            },
          ],
          subjects: [
            {
              id: 601,
              centralSubjectId: 901,
              officialAssignmentCode: 'BCA101',
              officialSubjectCode: 'BCA101',
              officialSubjectName: 'Mathematics I',
              effectiveCode: 'BCA101',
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
    });
    vi.mocked(academicService.listActiveCurriculumDeviations).mockResolvedValue([]);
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
    expect(await screen.findByText('Mathematics I')).toBeInTheDocument();
    expect(screen.getByText(/EG1: Open Elective/i)).toBeInTheDocument();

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
      centralCourseId: 103,
      sourceUniversityId: 1,
      sourceUniversityCode: 'OU',
      sourceUniversityName: 'Osmania University',
      adoptedAt: '2026-12-06T00:00:00Z',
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

    await waitFor(() =>
      expect(screen.getAllByRole('button', { name: /Adopt New Template/i })[0]).toBeEnabled()
    );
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

    // B5 Builder governance notice, official values, mandatory protection, & active deviation
    cleanup();
    vi.mocked(academicService.listActiveCurriculumDeviations).mockResolvedValue([
      {
        id: 700,
        collegeId: 10,
        curriculumId: 88,
        curriculumSubjectId: 300,
        targetField: 'CREDITS',
        authorizedValue: '5.00',
        reason: 'BOS Circular',
        provenanceRef: 'OU-BOS-2026',
        authorizedByUserId: 1,
        authorizedAt: '2026-12-07T00:00:00Z',
        consumedAt: null,
        status: 'ACTIVE',
      },
    ]);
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
      sourceCentralCurriculumId: 302,
      sourceSchemeLabel: 'CBCS',
      publishedAt: null,
      archivedAt: null,
      version: 0,
      createdAt: '2026-12-07T00:00:00Z',
      updatedAt: '2026-12-07T00:00:00Z',
      semesters: [
        {
          id: 200,
          curriculumId: 88,
          semesterNumber: 1,
          name: 'Semester 1',
          version: 0,
          createdAt: '2026-12-07T00:00:00Z',
          updatedAt: '2026-12-07T00:00:00Z',
          electiveGroups: [],
          subjects: [
            {
              id: 300,
              semesterId: 200,
              subjectId: 400,
              electiveGroupId: null,
              assignmentCode: 'CS101',
              snapshotSubjectCode: 'CS101',
              snapshotSubjectName: 'Programming in C',
              effectiveCode: 'CS101',
              unitType: 'THEORY',
              requirementType: 'CORE',
              credits: 4,
              maxMarks: 100,
              passingMarks: 40,
              displayOrder: 1,
              sourceCentralCsId: 500,
              centralSubjectId: 900,
              officialSubjectCode: 'OU-CS101',
              officialSubjectName: 'Programming in C',
              officialCredits: 4,
              officialMaxMarks: 100,
              officialPassingMarks: 40,
              isMandatoryOfficial: true,
              customizationOrigin: 'OFFICIAL_ADOPTED',
              version: 0,
              createdAt: '2026-12-07T00:00:00Z',
              updatedAt: '2026-12-07T00:00:00Z',
            },
          ],
          creditSummary: {
            coreCredits: 4,
            requiredElectiveCredits: 0,
            availableElectiveCredits: 0,
            totalRequiredCredits: 4,
          },
        },
      ],
      creditSummary: {
        totalCoreCredits: 4,
        totalRequiredElectiveCredits: 0,
        totalAvailableElectiveCredits: 0,
        totalRequiredCredits: 4,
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
    expect(await screen.findByText('Mandatory Official')).toBeInTheDocument();
    expect(screen.getByText(/Active Auth \(CREDITS\): 5\.00/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Remove' })).toBeDisabled();
  });

  it('B6/B7: SubjectsCatalogPage uses authoritative manualSubjectCreationAllowed and displays Official/Local origin', async () => {
    vi.mocked(academicService.getSummary).mockResolvedValue({
      activeCoursesCount: 0,
      draftCurriculaCount: 0,
      publishedCurriculaCount: 0,
      activeSubjectsCount: 1,
      universityReconciled: true,
      manualSubjectCreationAllowed: false,
      manualSubjectCreationBlockedReason: 'COLLEGE_COURSE_ADOPTION_REQUIRED',
    });
    vi.mocked(academicService.listSubjects).mockResolvedValue({
      content: [
        {
          id: 90,
          code: 'CS101',
          name: 'Programming in C',
          defaultUnitType: 'THEORY',
          status: 'ACTIVE',
          centralSubjectId: 900,
          officialSubjectCode: 'OU-CS101',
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
    expect(screen.getByText('Programming in C')).toBeInTheDocument();
    expect(screen.getByText('Official: OU-CS101')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Add Subject/i })).toBeDisabled();
    expect(screen.getByRole('button', { name: /Add Lab/i })).toBeDisabled();
    expect(screen.getByRole('button', { name: /Go to Courses/i })).toBeInTheDocument();

    // Once manualSubjectCreationAllowed is true, Add Subject / Add Lab are enabled
    cleanup();
    vi.mocked(academicService.getSummary).mockResolvedValue({
      activeCoursesCount: 1,
      draftCurriculaCount: 1,
      publishedCurriculaCount: 0,
      activeSubjectsCount: 1,
      universityReconciled: true,
      manualSubjectCreationAllowed: true,
      manualSubjectCreationBlockedReason: null,
    });
    renderWithQuery(<SubjectsCatalogPage />);
    expect(await screen.findByText('Programming in C')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Add Subject/i })).toBeEnabled();
    expect(screen.getByRole('button', { name: /Add Lab/i })).toBeEnabled();
  });

  it('TV-04: committed adoption followed by failed refetch does not report failed mutation or trigger duplicate adoption', async () => {
    const adoptedCourseDetail: CourseDetailResponse = {
      id: 50,
      code: 'BCOM',
      name: 'Bachelor of Commerce',
      degreeType: 'UG',
      durationSemesters: 6,
      status: 'ACTIVE',
      centralCourseId: 103,
      sourceUniversityId: 1,
      sourceUniversityCode: 'OU',
      sourceUniversityName: 'Osmania University',
      adoptedAt: '2026-12-06T00:00:00Z',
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

    vi.mocked(academicService.getCourseDetail)
      .mockResolvedValueOnce(adoptedCourseDetail)
      .mockRejectedValue(new ApiError('Transient refresh failure', { status: 503 }));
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

    await waitFor(() =>
      expect(screen.getAllByRole('button', { name: /Adopt New Template/i })[0]).toBeEnabled()
    );
    fireEvent.click(screen.getAllByRole('button', { name: /Adopt New Template/i })[0]);
    expect(await screen.findByText('Adopt New Central Curriculum Template')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Adopt Template as DRAFT/i }));

    expect(
      await screen.findByText(
        /was adopted as a new DRAFT curriculum, but refreshing the course detail failed\. Do not submit a second adoption\./i
      )
    ).toBeInTheDocument();
    expect(screen.queryByText(/Failed to adopt central curriculum template/i)).not.toBeInTheDocument();
    expect(academicService.adoptTemplate).toHaveBeenCalledTimes(1);

    fireEvent.click(screen.getByRole('button', { name: /Open Adopted Curriculum/i }));
    expect(await screen.findByText('Builder Route')).toBeInTheDocument();
    expect(academicService.adoptTemplate).toHaveBeenCalledTimes(1);
  });

  it('TV-05: consumed deviation authorization followed by failed refetch pauses mutations and prevents reuse', async () => {
    const baseSubject = {
      id: 300,
      semesterId: 200,
      subjectId: 400,
      electiveGroupId: null,
      assignmentCode: 'CS101',
      snapshotSubjectCode: 'CS101',
      snapshotSubjectName: 'Programming in C',
      effectiveCode: 'CS101',
      unitType: 'THEORY' as const,
      requirementType: 'CORE' as const,
      credits: 4,
      maxMarks: 100,
      passingMarks: 40,
      displayOrder: 1,
      sourceCentralCsId: 500,
      centralSubjectId: 900,
      officialSubjectCode: 'OU-CS101',
      officialSubjectName: 'Programming in C',
      officialCredits: 4,
      officialMaxMarks: 100,
      officialPassingMarks: 40,
      isMandatoryOfficial: true,
      customizationOrigin: 'OFFICIAL_ADOPTED' as const,
      version: 0,
      createdAt: '2026-12-07T00:00:00Z',
      updatedAt: '2026-12-07T00:00:00Z',
    };
    const initialDraft: CurriculumDetailResponse = {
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
      sourceCentralCurriculumId: 302,
      sourceSchemeLabel: 'CBCS',
      publishedAt: null,
      archivedAt: null,
      version: 0,
      createdAt: '2026-12-07T00:00:00Z',
      updatedAt: '2026-12-07T00:00:00Z',
      semesters: [
        {
          id: 200,
          curriculumId: 88,
          semesterNumber: 1,
          name: 'Semester 1',
          version: 0,
          createdAt: '2026-12-07T00:00:00Z',
          updatedAt: '2026-12-07T00:00:00Z',
          electiveGroups: [],
          subjects: [baseSubject],
          creditSummary: {
            coreCredits: 4,
            requiredElectiveCredits: 0,
            availableElectiveCredits: 0,
            totalRequiredCredits: 4,
          },
        },
      ],
      creditSummary: {
        totalCoreCredits: 4,
        totalRequiredElectiveCredits: 0,
        totalAvailableElectiveCredits: 0,
        totalRequiredCredits: 4,
      },
    };
    const updatedSubject = {
      ...baseSubject,
      credits: 5,
      customizationOrigin: 'DEVIATION_AUTHORIZED' as const,
      version: 1,
    };
    const refreshedDraft: CurriculumDetailResponse = {
      ...initialDraft,
      version: 1,
      semesters: [
        {
          ...initialDraft.semesters[0],
          subjects: [updatedSubject],
          creditSummary: {
            coreCredits: 5,
            requiredElectiveCredits: 0,
            availableElectiveCredits: 0,
            totalRequiredCredits: 5,
          },
        },
      ],
      creditSummary: {
        totalCoreCredits: 5,
        totalRequiredElectiveCredits: 0,
        totalAvailableElectiveCredits: 0,
        totalRequiredCredits: 5,
      },
    };

    vi.mocked(academicService.getCourseDetail).mockResolvedValue({
      id: 50,
      code: 'BCOM',
      name: 'Bachelor of Commerce',
      degreeType: 'UG',
      durationSemesters: 6,
      status: 'ACTIVE',
      centralCourseId: 103,
      version: 0,
      createdAt: '2026-12-06T00:00:00Z',
      updatedAt: '2026-12-06T00:00:00Z',
      curricula: [],
    });
    vi.mocked(academicService.listActiveCurriculumDeviations)
      .mockResolvedValueOnce([
        {
          id: 700,
          collegeId: 10,
          curriculumId: 88,
          curriculumSubjectId: 300,
          targetField: 'CREDITS',
          authorizedValue: '5.00',
          reason: 'BOS Circular',
          provenanceRef: 'OU-BOS-2026',
          authorizedByUserId: 1,
          authorizedAt: '2026-12-07T10:00:00Z',
          consumedAt: null,
          status: 'ACTIVE',
        },
      ])
      .mockResolvedValue([]);
    vi.mocked(academicService.getCurriculumDetail)
      .mockResolvedValueOnce(initialDraft)
      .mockRejectedValueOnce(new ApiError('Transient curriculum refresh failure', { status: 503 }))
      .mockResolvedValue(refreshedDraft);
    vi.mocked(academicService.updateAssignment).mockResolvedValue({
      curriculumId: 88,
      curriculumVersion: 1,
      data: updatedSubject,
      creditSummary: refreshedDraft.creditSummary,
    });

    useAuthStore.getState().setUser(collegeAdmin);
    renderWithQuery(
      <Routes>
        <Route
          path="/college/academic/courses/:courseId/curricula/:curriculumId"
          element={<CurriculumBuilderPage />}
        />
      </Routes>,
      ['/college/academic/courses/50/curricula/88']
    );

    expect(await screen.findByText(/Active Auth \(CREDITS\): 5\.00/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Edit' }));
    const creditsInput = await screen.findByLabelText(/Credits/i);
    fireEvent.change(creditsInput, { target: { value: '5.00' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save Assignment' }));

    expect(
      await screen.findByText(
        /Your last change was saved on the server, but refreshing the latest curriculum failed\. Editing, cloning, and publishing are paused until authoritative state is restored\./i
      )
    ).toBeInTheDocument();
    expect(academicService.updateAssignment).toHaveBeenCalledTimes(1);
    expect(screen.getByRole('button', { name: 'Edit' })).toBeDisabled();

    fireEvent.click(screen.getByRole('button', { name: /Refresh Authoritative Curriculum/i }));
    expect(await screen.findByText('Deviated Official')).toBeInTheDocument();
    expect(academicService.updateAssignment).toHaveBeenCalledTimes(1);
  });
});
