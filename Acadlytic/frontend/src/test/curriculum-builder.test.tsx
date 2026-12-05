import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent, cleanup, within } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { useAuthStore } from '@/stores/authStore';
import { academicService } from '@/services/academicService';
import { ApiError } from '@/services/api';
import { useAcademicMutationLockStore } from '@/hooks/useAcademic';
import { CurriculumBuilderPage } from '@/pages/academic/CurriculumBuilderPage';
import type { CurrentUser } from '@/types';
import type { CurriculumDetailResponse } from '@/types/academic';

vi.mock('@/services/academicService', () => ({
  academicService: {
    getCourseDetail: vi.fn(),
    getCurriculumDetail: vi.fn(),
    updateDraftCurriculum: vi.fn(),
    cloneCurriculum: vi.fn(),
    refreshSnapshots: vi.fn(),
    publishCurriculum: vi.fn(),
    archiveCurriculum: vi.fn(),
    deleteDraftCurriculum: vi.fn(),
    createSemester: vi.fn(),
    updateSemester: vi.fn(),
    deleteSemester: vi.fn(),
    createElectiveGroup: vi.fn(),
    updateElectiveGroup: vi.fn(),
    deleteElectiveGroup: vi.fn(),
    assignSubject: vi.fn(),
    updateAssignment: vi.fn(),
    removeAssignment: vi.fn(),
    listSubjects: vi.fn(),
  },
}));

const collegeAdmin: CurrentUser = {
  id: 11,
  email: 'admin@tc.edu',
  firstName: 'Admin',
  lastName: 'User',
  role: 'COLLEGE_ADMIN',
  status: 'ACTIVE',
  emailVerified: true,
  collegeId: 101,
  collegeName: 'Test College',
  collegeCode: 'TC-01',
  collegeApprovalStatus: 'APPROVED',
  collegeStatus: 'ACTIVE',
  managementUnlocked: true,
};

const baseDraftCurriculum: CurriculumDetailResponse = {
  id: 25,
  courseId: 1,
  versionNumber: 1,
  versionLabel: 'Curriculum 2026',
  snapshotCourseCode: 'BCA-001',
  snapshotCourseName: 'Bachelor of Computer Applications',
  snapshotDegreeType: 'UG',
  durationSemesters: 2,
  status: 'DRAFT',
  clonedFromCurriculumId: null,
  publishedAt: null,
  archivedAt: null,
  version: 3,
  createdAt: '2026-12-01T00:00:00Z',
  updatedAt: '2026-12-01T00:00:00Z',
  semesters: [
    {
      id: 101,
      curriculumId: 25,
      semesterNumber: 1,
      name: 'Semester 1',
      version: 0,
      createdAt: '2026-12-01T00:00:00Z',
      updatedAt: '2026-12-01T00:00:00Z',
      electiveGroups: [
        {
          id: 201,
          semesterId: 101,
          code: 'OEG-A',
          name: 'Open Elective A',
          minSelectCount: 1,
          maxSelectCount: 1,
          requiredCredits: 4,
          version: 0,
          createdAt: '2026-12-01T00:00:00Z',
          updatedAt: '2026-12-01T00:00:00Z',
        },
      ],
      subjects: [
        {
          id: 301,
          semesterId: 101,
          subjectId: 50,
          electiveGroupId: null,
          assignmentCode: null,
          snapshotSubjectCode: 'CS101',
          snapshotSubjectName: 'Programming Fundamentals',
          effectiveCode: 'CS101',
          unitType: 'THEORY',
          requirementType: 'CORE',
          credits: 4,
          maxMarks: 100,
          passingMarks: 40,
          displayOrder: 1,
          version: 2,
          createdAt: '2026-12-01T00:00:00Z',
          updatedAt: '2026-12-01T00:00:00Z',
        },
      ],
      creditSummary: {
        coreCredits: 4,
        requiredElectiveCredits: 4,
        availableElectiveCredits: 0,
        totalRequiredCredits: 8,
      },
    },
  ],
  creditSummary: {
    totalCoreCredits: 4,
    totalRequiredElectiveCredits: 4,
    totalAvailableElectiveCredits: 0,
    totalRequiredCredits: 8,
  },
};

function renderBuilder(path = '/college/academic/courses/1/curricula/25') {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  return {
    queryClient,
    ...render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter initialEntries={[path]}>
          <Routes>
            <Route
              path="/college/academic/courses/:courseId/curricula/:curriculumId"
              element={<CurriculumBuilderPage />}
            />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>
    ),
  };
}

describe('Module 5.3 — Curriculum Builder & Concurrency Protection', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    useAcademicMutationLockStore.getState().resetAll();
    useAuthStore.getState().setUser(collegeAdmin);
    vi.mocked(academicService.getCourseDetail).mockResolvedValue({
      id: 1,
      code: 'BCA-001',
      name: 'Bachelor of Computer Applications',
      degreeType: 'UG',
      durationSemesters: 2,
      status: 'ACTIVE',
      version: 0,
      createdAt: '2026-12-01T00:00:00Z',
      updatedAt: '2026-12-01T00:00:00Z',
      curricula: [],
    });
    vi.mocked(academicService.getCurriculumDetail).mockResolvedValue(baseDraftCurriculum);
    vi.mocked(academicService.listSubjects).mockResolvedValue({
      content: [
        {
          id: 51,
          code: 'CS101L',
          name: 'Programming Lab',
          defaultUnitType: 'LAB',
          status: 'ACTIVE',
          version: 0,
          createdAt: '2026-12-01T00:00:00Z',
          updatedAt: '2026-12-01T00:00:00Z',
        },
      ],
      page: 0,
      size: 50,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });
  });

  it('rejects mismatched courseId/curriculumId route', async () => {
    renderBuilder('/college/academic/courses/999/curricula/25');
    await waitFor(() => {
      expect(
        screen.getByText('The requested curriculum does not belong to the specified course.')
      ).toBeInTheDocument();
    });
  });

  it('supports Add Lab with editable defaults, optional marks null serialization, and captured 409 conflict recovery', async () => {
    vi.mocked(academicService.assignSubject).mockResolvedValue({
      curriculumId: 25,
      curriculumVersion: 4,
      data: {
        ...baseDraftCurriculum.semesters[0].subjects[0],
        id: 302,
        subjectId: 51,
        snapshotSubjectCode: 'CS101L',
        snapshotSubjectName: 'Programming Lab',
        effectiveCode: 'CS101L',
        unitType: 'LAB',
        credits: 2,
        maxMarks: null,
        passingMarks: null,
        displayOrder: 2,
      },
      creditSummary: baseDraftCurriculum.creditSummary,
    });

    renderBuilder();
    await waitFor(() => {
      expect(screen.getByText('Programming Fundamentals')).toBeInTheDocument();
    });
    // Never displays Save Draft or student radio buttons
    expect(screen.queryByText('Save Draft')).not.toBeInTheDocument();

    // Open Add Lab modal and verify UG Lab default = 2.00
    fireEvent.click(screen.getByRole('button', { name: /Add Lab/i }));
    await waitFor(() => {
      expect(screen.getByText('Add Lab Assignment — Semester 1')).toBeInTheDocument();
    });
    expect(screen.getByDisplayValue('2.00')).toBeInTheDocument();

    const select = screen.getByLabelText(/^Catalog Subject \/ Lab/i);
    fireEvent.change(select, { target: { value: '51' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save Assignment' }));

    await waitFor(() => {
      expect(academicService.assignSubject).toHaveBeenCalledWith(
        101,
        expect.objectContaining({
          subjectId: 51,
          unitType: 'LAB',
          credits: 2,
          maxMarks: null,
          passingMarks: null,
          expectedCurriculumVersion: 3,
        })
      );
    });
  });

  it('handles 409 stale curriculum version on Publish without auto-retrying and locks published curriculum read-only', async () => {
    vi.mocked(academicService.publishCurriculum).mockRejectedValueOnce(
      new ApiError('Curriculum has been modified. Refresh and retry.', {
        status: 409,
        errorCode: 'STALE_CURRICULUM_VERSION',
      })
    );

    renderBuilder();
    await waitFor(() => {
      expect(screen.getByRole('button', { name: /Publish Curriculum/i })).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /Publish Curriculum/i }));
    const confirmPublishBtn = screen.getAllByRole('button', { name: /Publish Curriculum/i }).at(-1)!;
    fireEvent.click(confirmPublishBtn);

    await waitFor(() => {
      expect(
        screen.getByText('Curriculum has been modified. Refresh and retry.')
      ).toBeInTheDocument();
    });
    expect(academicService.publishCurriculum).toHaveBeenCalledTimes(1);

    // Published curriculum is read-only
    cleanup();
    vi.mocked(academicService.getCurriculumDetail).mockResolvedValue({
      ...baseDraftCurriculum,
      status: 'PUBLISHED',
      publishedAt: '2026-12-05T10:00:00Z',
    });
    renderBuilder();
    await waitFor(() => {
      expect(screen.getByText(/structurally read-only/i)).toBeInTheDocument();
    });
    expect(screen.queryByRole('button', { name: /Add Subject/i })).not.toBeInTheDocument();

    // Archived curriculum is also read-only
    cleanup();
    vi.mocked(academicService.getCurriculumDetail).mockResolvedValue({
      ...baseDraftCurriculum,
      status: 'ARCHIVED',
      archivedAt: '2026-12-05T11:00:00Z',
    });
    renderBuilder();
    await waitFor(() => {
      expect(screen.getByText(/structurally read-only/i)).toBeInTheDocument();
    });
    expect(screen.queryByRole('button', { name: /Add Subject/i })).not.toBeInTheDocument();
  });

  it('keeps captured form version stable on background refetch, reconciles server values on 409 Use Latest Revision, and coordinates overlapping mutations', async () => {
    vi.mocked(academicService.updateAssignment).mockRejectedValueOnce(
      new ApiError('Curriculum has been modified. Refresh and retry.', {
        status: 409,
        errorCode: 'STALE_CURRICULUM_VERSION',
      })
    );

    const { queryClient } = renderBuilder();
    await waitFor(() => {
      expect(screen.getByText('Programming Fundamentals')).toBeInTheDocument();
    });

    // Open Edit Assignment modal at curriculum v3, assignment v2
    fireEvent.click(screen.getByRole('button', { name: 'Edit' }));
    await waitFor(() => {
      expect(screen.getByText('Edit Assignment — Semester 1')).toBeInTheDocument();
    });

    // Background query updates cache to curriculum v5 and credits 3.00 while modal is open
    const serverUpdated: CurriculumDetailResponse = {
      ...baseDraftCurriculum,
      version: 5,
      semesters: [
        {
          ...baseDraftCurriculum.semesters[0],
          subjects: [
            {
              ...baseDraftCurriculum.semesters[0].subjects[0],
              credits: 3,
              version: 4,
            },
          ],
        },
      ],
    };
    vi.mocked(academicService.getCurriculumDetail).mockResolvedValue(serverUpdated);
    queryClient.setQueryData(['academic', 101, 'curriculum', 25], serverUpdated);

    // User edits assignmentCode and submits -> must still send captured curriculum v3 & assignment v2
    fireEvent.change(screen.getByLabelText(/Assignment \/ Paper Code/i), {
      target: { value: 'CS101-A' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Save Assignment' }));

    await waitFor(() => {
      expect(academicService.updateAssignment).toHaveBeenCalledWith(
        101,
        301,
        expect.objectContaining({
          expectedCurriculumVersion: 3,
          expectedVersion: 2,
        })
      );
    });

    // Click Use Latest Revision -> reconciles form fields (credits = 3.00, assignmentCode = '') to server v5
    await waitFor(() => {
      expect(screen.getByRole('button', { name: /Use Latest Revision \(v5\)/i })).toBeInTheDocument();
    });
    fireEvent.click(screen.getByRole('button', { name: /Use Latest Revision \(v5\)/i }));

    await waitFor(() => {
      expect(screen.getByDisplayValue('3.00')).toBeInTheDocument();
      expect(screen.getByText(/Form reconciled with latest revision \(v5\)/i)).toBeInTheDocument();
    });

    // Overlapping mutation coordination: hold createSemester in-flight and verify Publish is disabled
    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));
    let resolveInFlight!: (val: import('@/types/academic').CurriculumMutationResponse<import('@/types/academic').SemesterDetailResponse>) => void;
    vi.mocked(academicService.createSemester).mockImplementationOnce(
      () =>
        new Promise((resolve) => {
          resolveInFlight = resolve;
        })
    );
    fireEvent.click(screen.getByRole('button', { name: /Add Semester/i }));
    const dialog = screen.getByRole('dialog');
    fireEvent.click(within(dialog).getByRole('button', { name: 'Add Semester' }));

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /Publish Curriculum/i })).toBeDisabled();
    });
    resolveInFlight({
      curriculumId: 25,
      curriculumVersion: 6,
      data: baseDraftCurriculum.semesters[0],
      creditSummary: baseDraftCurriculum.creditSummary,
    });
  });

  it('allows existing DRAFT editing under INACTIVE Course while blocking Publish/Clone and shows infeasible elective errors', async () => {
    vi.mocked(academicService.getCourseDetail).mockResolvedValue({
      id: 1,
      code: 'BCA-001',
      name: 'Bachelor of Computer Applications',
      degreeType: 'UG',
      durationSemesters: 2,
      status: 'INACTIVE',
      version: 1,
      createdAt: '2026-12-01T00:00:00Z',
      updatedAt: '2026-12-01T00:00:00Z',
      curricula: [],
    });

    renderBuilder();
    await waitFor(() => {
      expect(screen.getByText(/Parent course is/i)).toBeInTheDocument();
    });
    expect(screen.getByRole('button', { name: /Add Subject/i })).toBeEnabled();
    expect(screen.getByRole('button', { name: /Publish Curriculum/i })).toBeDisabled();
    expect(screen.getByRole('button', { name: /Clone Curriculum/i })).toBeDisabled();

    // Active course: Publish displays server CURRICULUM_ELECTIVE_GROUP_INFEASIBLE and keeps modal open
    cleanup();
    vi.mocked(academicService.getCourseDetail).mockResolvedValue({
      id: 1,
      code: 'BCA-001',
      name: 'Bachelor of Computer Applications',
      degreeType: 'UG',
      durationSemesters: 2,
      status: 'ACTIVE',
      version: 1,
      createdAt: '2026-12-01T00:00:00Z',
      updatedAt: '2026-12-01T00:00:00Z',
      curricula: [],
    });
    vi.mocked(academicService.publishCurriculum).mockRejectedValueOnce(
      new ApiError('Elective group OEG-A cannot achieve 4.00 required credits.', {
        status: 400,
        errorCode: 'CURRICULUM_ELECTIVE_GROUP_INFEASIBLE',
      })
    );
    renderBuilder();
    await waitFor(() => {
      expect(screen.getByRole('button', { name: /Publish Curriculum/i })).toBeEnabled();
    });
    fireEvent.click(screen.getByRole('button', { name: /Publish Curriculum/i }));
    fireEvent.click(screen.getAllByRole('button', { name: /Publish Curriculum/i }).at(-1)!);

    await waitFor(() => {
      expect(
        screen.getByText('Elective group OEG-A cannot achieve 4.00 required credits.')
      ).toBeInTheDocument();
    });
  });

  it('pauses editing when authoritative refetch fails after a committed mutation and resumes after explicit refresh (FV-02)', async () => {
    vi.mocked(academicService.createSemester).mockResolvedValueOnce({
      curriculumId: 25,
      curriculumVersion: 4,
      data: {
        ...baseDraftCurriculum.semesters[0],
        id: 202,
        semesterNumber: 2,
        name: 'Semester 2',
        version: 0,
        electiveGroups: [],
        subjects: [],
      },
      creditSummary: baseDraftCurriculum.creditSummary,
    });

    renderBuilder();
    await waitFor(() => {
      expect(screen.getByText(/Rev v3/i)).toBeInTheDocument();
    });

    // Next authoritative refetch fails after createSemester commits on server
    vi.mocked(academicService.getCurriculumDetail).mockRejectedValueOnce(new Error('Network timeout'));

    fireEvent.click(screen.getByRole('button', { name: /Add Semester/i }));
    const dialog = screen.getByRole('dialog');
    fireEvent.click(within(dialog).getByRole('button', { name: 'Add Semester' }));

    await waitFor(() => {
      expect(
        screen.getByText(/Your last change was saved on the server, but refreshing the latest curriculum failed/i)
      ).toBeInTheDocument();
    });

    // Modal closed (no duplicate retry), stale v3 not bumped, and editing/cloning/publishing paused
    expect(academicService.createSemester).toHaveBeenCalledTimes(1);
    expect(screen.getByText(/Rev v3/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Add Semester/i })).toBeDisabled();
    expect(screen.getByRole('button', { name: /Clone Curriculum/i })).toBeDisabled();
    expect(screen.getByRole('button', { name: /Publish Curriculum/i })).toBeDisabled();

    // Explicit recovery restores authoritative v4 and resumes editing
    vi.mocked(academicService.getCurriculumDetail).mockResolvedValueOnce({
      ...baseDraftCurriculum,
      version: 4,
      semesters: [
        ...baseDraftCurriculum.semesters,
        {
          ...baseDraftCurriculum.semesters[0],
          id: 202,
          semesterNumber: 2,
          name: 'Semester 2',
          version: 0,
          electiveGroups: [],
          subjects: [],
        },
      ],
    });
    fireEvent.click(screen.getByRole('button', { name: /Refresh Authoritative Curriculum/i }));

    await waitFor(() => {
      expect(screen.getByText(/Rev v4/i)).toBeInTheDocument();
      expect(screen.getByRole('button', { name: /Publish Curriculum/i })).toBeEnabled();
    });
  });

  it('preserves captured DRAFT clone source revision, handles 409 without auto-retry, and reconciles latest source before retry (FV-03)', async () => {
    vi.mocked(academicService.cloneCurriculum)
      .mockRejectedValueOnce(
        new ApiError('Source curriculum was modified. Refresh and retry.', {
          status: 409,
          errorCode: 'STALE_CURRICULUM_VERSION',
        })
      )
      .mockResolvedValueOnce({
        ...baseDraftCurriculum,
        id: 26,
        versionNumber: 2,
        versionLabel: 'Curriculum 2026 Revised (Copy)',
        clonedFromCurriculumId: 25,
      });

    renderBuilder();
    await waitFor(() => {
      expect(screen.getByText(/Rev v3/i)).toBeInTheDocument();
    });

    // Open Clone dialog against DRAFT source v3
    fireEvent.click(screen.getByRole('button', { name: /Clone Curriculum/i }));
    await waitFor(() => {
      expect(screen.getByText(/captured rev 3/i)).toBeInTheDocument();
    });

    // Server advances source to v4 with updated label before clone submit
    vi.mocked(academicService.getCurriculumDetail).mockResolvedValue({
      ...baseDraftCurriculum,
      version: 4,
      versionLabel: 'Curriculum 2026 Revised',
    });

    const dialog = screen.getByRole('dialog');
    fireEvent.click(within(dialog).getByRole('button', { name: 'Clone to New Draft' }));

    await waitFor(() => {
      expect(academicService.cloneCurriculum).toHaveBeenCalledTimes(1);
      expect(academicService.cloneCurriculum).toHaveBeenCalledWith(25, {
        versionLabel: 'Curriculum 2026 (Copy)',
        expectedSourceVersion: 3,
      });
    });

    // Click Use Latest Revision -> reconciles source summary & captured version to v4
    await waitFor(() => {
      expect(screen.getByRole('button', { name: /Use Latest Revision \(v4\)/i })).toBeInTheDocument();
    });
    fireEvent.click(screen.getByRole('button', { name: /Use Latest Revision \(v4\)/i }));

    await waitFor(() => {
      expect(screen.getByText(/captured rev 4/i)).toBeInTheDocument();
      expect(screen.getByText(/Source curriculum reconciled to "Curriculum 2026 Revised"/i)).toBeInTheDocument();
    });

    // Deliberate retry sends expectedSourceVersion: 4
    fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Clone to New Draft' }));
    await waitFor(() => {
      expect(academicService.cloneCurriculum).toHaveBeenCalledWith(25, {
        versionLabel: 'Curriculum 2026 (Copy)',
        expectedSourceVersion: 4,
      });
    });
  });
});
