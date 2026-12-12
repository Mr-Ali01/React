import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent, cleanup } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { useAuthStore } from '@/stores/authStore';
import { studentService } from '@/services/studentService';
import { academicService } from '@/services/academicService';
import { batchSectionMentorService } from '@/services/batchSectionMentorService';
import { StudentRegistrationPage } from '@/pages/students/StudentRegistrationPage';
import { StudentDirectoryPage } from '@/pages/students/StudentDirectoryPage';
import { StudentProfilePage } from '@/pages/students/StudentProfilePage';
import {
  COLLEGE_ADMIN_APPROVED_NAV_GROUPS,
  SUPER_ADMIN_NAV_GROUPS,
} from '@/config/navigation';
import type { CurrentUser } from '@/types';
import type {
  SemesterAllocationPreviewResponse,
  StudentProfileResponse,
  StudentRegistrationResponse,
  StudentSemesterEnrollmentResponse,
} from '@/types/students';

vi.mock('@/services/studentService', () => ({
  studentService: {
    getSummary: vi.fn(),
    listStudents: vi.fn(),
    getProfile: vi.fn(),
    updateProfile: vi.fn(),
    correctHallTicket: vi.fn(),
    uploadDocument: vi.fn(),
    deleteDocument: vi.fn(),
    getDocumentDownloadUrl: vi.fn(() => '/api/v1/college/students/1/documents/1/download'),
    submitRegistration: vi.fn(),
    previewSemesterAllocation: vi.fn(),
    listEnrollmentSemesters: vi.fn(),
    allocateSemesterElectives: vi.fn(),
  },
}));

vi.mock('@/services/academicService', () => ({
  academicService: { listCourses: vi.fn() },
}));

vi.mock('@/services/batchSectionMentorService', () => ({
  batchSectionMentorService: {
    listBatches: vi.fn(),
    listSections: vi.fn(),
  },
}));

const collegeOwner: CurrentUser = {
  id: 11,
  email: 'owner@college.test',
  firstName: 'College',
  lastName: 'Owner',
  role: 'COLLEGE_OWNER',
  collegeId: 7,
  status: 'ACTIVE',
  collegeApprovalStatus: 'APPROVED',
  collegeStatus: 'ACTIVE',
  emailVerified: true,
  managementUnlocked: true,
};

const samplePreview: SemesterAllocationPreviewResponse = {
  batchId: 201,
  batchCode: 'BCA-2026',
  curriculumId: 301,
  curriculumVersionNumber: 1,
  curriculumVersionLabel: 'v1.0',
  semesterId: 401,
  semesterNumber: 1,
  semesterName: 'Semester 1',
  mandatorySubjects: [
    {
      curriculumSubjectId: 1001,
      effectiveCode: 'CS101',
      effectiveName: 'Programming Fundamentals',
      unitType: 'THEORY',
      requirementType: 'CORE',
      credits: 4,
      maxMarks: 100,
      passingMarks: 40,
      electiveGroupId: null,
    },
  ],
  electiveGroups: [
    {
      electiveGroupId: 501,
      code: 'EL-1',
      name: 'Core Electives',
      minSelectCount: 1,
      maxSelectCount: 1,
      requiredCredits: 3,
      options: [
        {
          curriculumSubjectId: 1002,
          effectiveCode: 'EL101',
          effectiveName: 'Cloud Basics',
          unitType: 'THEORY',
          requirementType: 'ELECTIVE',
          credits: 3,
          maxMarks: 100,
          passingMarks: 40,
          electiveGroupId: 501,
        },
      ],
    },
  ],
};

const sampleProfile: StudentProfileResponse = {
  id: 501,
  collegeId: 7,
  studentCode: 'BCA-2026-0001',
  fullName: 'Aarav R. Mehta',
  dateOfBirth: '2004-08-14',
  gender: 'MALE',
  email: 'aarav@acad.test',
  phone: '9876543210',
  guardianName: 'Rajesh Mehta',
  guardianPhone: '9876500000',
  addressLine: 'Dwarka, New Delhi',
  universityRegistrationNumber: 'OU-REG-001',
  status: 'ACTIVE',
  version: 1,
  createdAt: '2026-07-01T10:00:00Z',
  updatedAt: '2026-07-01T10:00:00Z',
  enrollments: [
    {
      id: 601,
      collegeId: 7,
      studentId: 501,
      courseId: 101,
      courseCode: 'BCA',
      courseName: 'Bachelor of Computer Applications',
      curriculumId: 301,
      curriculumVersionNumber: 1,
      curriculumVersionLabel: 'v1.0',
      academicYearId: 801,
      academicYearCode: '2026-2027',
      academicYearName: 'Academic Year 2026-2027',
      batchId: 201,
      batchCode: 'BCA-2026',
      batchName: 'BCA 2026',
      sectionId: 701,
      sectionCode: 'A',
      sectionName: 'Section A',
      hallTicketNumber: 'HT2026BCA001',
      sectionRollNumber: 1,
      admissionDate: '2026-07-01',
      startingSemesterNumber: 1,
      currentSemesterNumber: 1,
      lifecycleStatus: 'ACTIVE',
      version: 1,
      createdAt: '2026-07-01T10:00:00Z',
      updatedAt: '2026-07-01T10:00:00Z',
    },
  ],
  documents: [],
  lifecycleEvents: [],
};

function renderWithQuery(ui: React.ReactElement, initialEntries: string[] = ['/']) {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={initialEntries}>{ui}</MemoryRouter>
    </QueryClientProvider>
  );
}

describe('Module 6.4 Student Registration & Subject Allocation UI', () => {
  beforeEach(() => {
    cleanup();
    vi.clearAllMocks();
    useAuthStore.setState({
      user: collegeOwner,
      isAuthenticated: true,
      isLoading: false,
      isInitialized: true,
    });

    vi.mocked(academicService.listCourses).mockResolvedValue({
      content: [
        {
          id: 101,
          code: 'BCA',
          name: 'Bachelor of Computer Applications',
          degreeType: 'UG',
          durationSemesters: 6,
          status: 'ACTIVE',
        },
      ],
      page: 0,
      size: 100,
      totalElements: 1,
      totalPages: 1,
    } as never);

    vi.mocked(batchSectionMentorService.listBatches).mockResolvedValue({
      content: [
        {
          id: 201,
          collegeId: 7,
          courseId: 101,
          courseCode: 'BCA',
          courseName: 'Bachelor of Computer Applications',
          curriculumId: 301,
          curriculumVersionNumber: 1,
          curriculumVersionLabel: 'v1.0',
          academicYearId: 801,
          academicYearCode: '2026-2027',
          academicYearName: 'Academic Year 2026-2027',
          code: 'BCA-2026',
          name: 'BCA 2026',
          intakeCapacity: 60,
          sectionRequired: true,
          status: 'ACTIVE',
          activeStudentCount: 10,
          activeSectionCount: 1,
          version: 1,
          createdAt: '2026-07-01T00:00:00Z',
          updatedAt: '2026-07-01T00:00:00Z',
        },
      ],
      page: 0,
      size: 100,
      totalElements: 1,
      totalPages: 1,
    } as never);

    vi.mocked(batchSectionMentorService.listSections).mockResolvedValue({
      content: [
        {
          id: 701,
          collegeId: 7,
          batchId: 201,
          batchCode: 'BCA-2026',
          code: 'A',
          name: 'Section A',
          capacity: 60,
          status: 'ACTIVE',
          currentStrength: 10,
          mentorCount: 1,
          version: 1,
          createdAt: '2026-07-01T00:00:00Z',
          updatedAt: '2026-07-01T00:00:00Z',
        },
      ],
      page: 0,
      size: 100,
      totalElements: 1,
      totalPages: 1,
    } as never);

    vi.mocked(studentService.previewSemesterAllocation).mockResolvedValue(samplePreview);
  });

  it('exposes Register Student only in college navigation', () => {
    const collegeChildren = COLLEGE_ADMIN_APPROVED_NAV_GROUPS.flatMap((g) => g.items).flatMap(
      (i) => i.children ?? []
    );
    expect(collegeChildren.some((c) => c.to === '/college/students/register' && c.available)).toBe(
      true
    );
    const saItems = SUPER_ADMIN_NAV_GROUPS.flatMap((g) => g.items);
    expect(saItems.some((i) => i.to?.includes('/college/students/register'))).toBe(false);
  });

  it('renders Register Student button on Directory while keeping row actions View Profile only', async () => {
    vi.mocked(studentService.getSummary).mockResolvedValue({
      totalStudents: 1,
      activeStudents: 1,
      draftStudents: 0,
      inactiveStudents: 0,
      activeEnrollments: 1,
    });
    vi.mocked(studentService.listStudents).mockResolvedValue({
      content: [
        {
          id: 501,
          studentCode: 'BCA-2026-0001',
          hallTicketNumber: 'HT2026BCA001',
          fullName: 'Aarav R. Mehta',
          email: 'aarav@acad.test',
          phone: '9876543210',
          status: 'ACTIVE',
          primaryEnrollmentId: 601,
          courseCode: 'BCA',
          courseName: 'Bachelor of Computer Applications',
          batchCode: 'BCA-2026',
          sectionCode: 'A',
          academicYearCode: '2026-2027',
          currentSemesterNumber: 1,
          lifecycleStatus: 'ACTIVE',
        },
      ],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });

    renderWithQuery(<StudentDirectoryPage />);
    expect(await screen.findByRole('button', { name: /register student/i })).toBeInTheDocument();
    expect(await screen.findByRole('button', { name: /view profile/i })).toBeInTheDocument();
  });

  it('loads allocation preview and submits REGISTER_AND_ENROLL with selected electives', async () => {
    const regResponse: StudentRegistrationResponse = {
      student: sampleProfile,
      enrollment: sampleProfile.enrollments[0],
      semesterEnrollment: null,
    };
    vi.mocked(studentService.submitRegistration).mockResolvedValue(regResponse);

    renderWithQuery(
      <Routes>
        <Route path="/college/students/register" element={<StudentRegistrationPage />} />
        <Route path="/college/students/:studentId" element={<div>Profile Redirected</div>} />
      </Routes>,
      ['/college/students/register']
    );

    fireEvent.change(screen.getByPlaceholderText(/ayesha rahman/i), {
      target: { value: 'Ayesha Rahman' },
    });

    const courseSelect = await screen.findByLabelText(/course \*/i);
    await waitFor(() => expect(courseSelect.querySelectorAll('option').length).toBeGreaterThan(1));
    fireEvent.change(courseSelect, { target: { value: '101' } });

    const batchSelect = await screen.findByLabelText(/batch \*/i);
    await waitFor(() => expect(batchSelect.querySelectorAll('option').length).toBeGreaterThan(1));
    fireEvent.change(batchSelect, { target: { value: '201' } });

    expect(await screen.findByText(/Programming Fundamentals/i)).toBeInTheDocument();
    expect(await screen.findByText(/Cloud Basics/i)).toBeInTheDocument();

    const electiveCheckbox = screen.getByRole('checkbox');
    fireEvent.click(electiveCheckbox);

    fireEvent.click(screen.getByRole('button', { name: /register & enroll/i }));

    await waitFor(() => {
      expect(studentService.submitRegistration).toHaveBeenCalledWith(
        expect.objectContaining({
          mode: 'REGISTER_AND_ENROLL',
          courseId: 101,
          batchId: 201,
          selectedElectiveCurriculumSubjectIds: [1002],
        })
      );
    });
    expect(await screen.findByText('Profile Redirected')).toBeInTheDocument();
  });

  it('displays semester subjects and completes pending electives on StudentProfilePage', async () => {
    const pendingSem: StudentSemesterEnrollmentResponse = {
      id: 901,
      enrollmentId: 601,
      curriculumId: 301,
      semesterId: 401,
      academicYearId: 801,
      academicYearCode: '2026-2027',
      semesterNumber: 1,
      sectionId: 701,
      sectionCodeSnapshot: 'A',
      sectionNameSnapshot: 'Section A',
      sectionRollNumber: 1,
      status: 'ACTIVE',
      electiveSelectionStatus: 'PENDING_SELECTION',
      promotedAt: null,
      version: 1,
      createdAt: '2026-07-01T10:00:00Z',
      subjectAllocations: [
        {
          id: 1,
          curriculumSubjectId: 1001,
          subjectCode: 'CS101',
          subjectName: 'Programming Fundamentals',
          unitType: 'THEORY',
          requirementType: 'CORE',
          credits: 4,
          maxMarks: 100,
          passingMarks: 40,
          allocationSource: 'AUTO_MANDATORY',
          status: 'ALLOCATED',
          createdAt: '2026-07-01T10:00:00Z',
        },
      ],
    };
    vi.mocked(studentService.getProfile).mockResolvedValue(sampleProfile);
    vi.mocked(studentService.listEnrollmentSemesters).mockResolvedValue([pendingSem]);
    vi.mocked(studentService.allocateSemesterElectives).mockResolvedValue({
      ...pendingSem,
      electiveSelectionStatus: 'COMPLETED',
    });

    renderWithQuery(
      <Routes>
        <Route path="/college/students/:studentId" element={<StudentProfilePage />} />
      </Routes>,
      ['/college/students/501']
    );

    const enrollmentsTab = await screen.findByRole('button', { name: /academic placement/i });
    fireEvent.click(enrollmentsTab);

    expect(await screen.findByRole('button', { name: /add course enrollment/i })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /semester subjects/i }));

    expect(await screen.findByText('Programming Fundamentals')).toBeInTheDocument();
    const checkbox = await screen.findByRole('checkbox');
    fireEvent.click(checkbox);
    fireEvent.click(screen.getByRole('button', { name: /save elective selection/i }));

    await waitFor(() => {
      expect(studentService.allocateSemesterElectives).toHaveBeenCalledWith(601, 1, {
        selectedElectiveCurriculumSubjectIds: [1002],
        expectedSemesterEnrollmentVersion: 1,
      });
    });
  });
});
