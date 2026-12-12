import Swal from 'sweetalert2';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent, cleanup } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { useAuthStore } from '@/stores/authStore';
import { studentService, StudentResponseContractError } from '@/services/studentService';
import { ApiError } from '@/services/api';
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

vi.mock('@/services/studentService', async (importOriginal) => ({
  ...await importOriginal<typeof import('@/services/studentService')>(),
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

function renderRegistration(query = '') {
  renderWithQuery(
    <Routes>
      <Route path="/college/students/register" element={<StudentRegistrationPage />} />
      <Route path="/college/students/:studentId" element={<StudentProfilePage />} />
    </Routes>,
    [`/college/students/register${query}`]
  );
}

async function fillNewPlacement() {
  fireEvent.change(await screen.findByPlaceholderText(/ayesha rahman/i), {
    target: { value: 'Ayesha Rahman' },
  });
  const course = screen.getByLabelText(/course \*/i);
  await waitFor(() => expect(course.querySelectorAll('option').length).toBeGreaterThan(1));
  fireEvent.change(course, { target: { value: '101' } });
  const batch = screen.getByLabelText(/batch \*/i);
  await waitFor(() => expect(batch.querySelectorAll('option').length).toBeGreaterThan(1));
  fireEvent.change(batch, { target: { value: '201' } });
}

async function fillFinalFields() {
  const fields = [
    [/date of birth/i, '2003-11-09'], [/^gender/i, 'FEMALE'],
    [/^email/i, 'm67.meera.iyer@example.com'], [/^mobile number/i, '2025550103'],
    [/^guardian name/i, 'Iyer Test Guardian'], [/^guardian mobile/i, '2025550123'],
    [/^residential address/i, '13 Test Lane, Hyderabad'], [/hall ticket number/i, '0026MSC003S'],
  ] as const;
  for (const [label, value] of fields) fireEvent.change(screen.getByLabelText(label), { target: { value } });
  const section = screen.getByLabelText(/^section \*$/i);
  await waitFor(() => expect(section.querySelector('option[value="701"]')).not.toBeNull());
  fireEvent.change(section, { target: { value: '701' } });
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

  it('loads the Semester 3 preview and submits REGISTER_AND_ENROLL with both selected electives', async () => {
    const regResponse: StudentRegistrationResponse = {
      student: sampleProfile,
      enrollment: sampleProfile.enrollments[0],
      semesterEnrollment: null,
    };
    vi.mocked(studentService.submitRegistration).mockResolvedValue(regResponse);
    const group = samplePreview.electiveGroups[0];
    vi.mocked(studentService.previewSemesterAllocation).mockImplementation(async (_batch, semester) => ({
      ...samplePreview, semesterNumber: semester, semesterName: `Semester ${semester}`,
      electiveGroups: [
        { ...group, code: 'CS303', requiredCredits: 4,
          options: [{ ...group.options[0], effectiveCode: 'CS303A-A', credits: 4 }] },
        { ...group, electiveGroupId: 502, code: 'CS304', requiredCredits: 2,
          options: [{ ...group.options[0], curriculumSubjectId: 1003, effectiveCode: 'CS304B-B', electiveGroupId: 502, credits: 2 }] },
      ],
    }));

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
    expect(screen.getByText(/no section assigned/i)).toBeInTheDocument();
    const sectionSelect = screen.getByLabelText(/^section \*$/i);
    await waitFor(() => expect(sectionSelect.querySelector('option[value="701"]')).not.toBeNull());
    fireEvent.change(sectionSelect, { target: { value: '701' } });
    expect(screen.getByText(/section roll number will be assigned automatically/i)).toBeInTheDocument();
    expect(screen.queryByRole('spinbutton', { name: /section roll/i })).not.toBeInTheDocument();
    await fillFinalFields();
    fireEvent.change(screen.getByLabelText(/starting semester/i), { target: { value: '3' } });
    expect(await screen.findByText(/senior entry starts this enrollment in semester 3/i)).toBeInTheDocument();
    fireEvent.click(await screen.findByRole('checkbox', { name: /CS303A-A/i }));
    fireEvent.click(screen.getByRole('checkbox', { name: /CS304B-B/i }));

    fireEvent.click(screen.getByRole('button', { name: /register & enroll/i }));

    await waitFor(() => {
      expect(studentService.submitRegistration).toHaveBeenCalledWith(
        expect.objectContaining({
          mode: 'REGISTER_AND_ENROLL',
          courseId: 101,
          batchId: 201,
          sectionId: 701,
          startingSemesterNumber: 3,
          selectedElectiveCurriculumSubjectIds: [1002, 1003],
        })
      );
    });
    expect(vi.mocked(studentService.submitRegistration).mock.calls[0][0]).not.toHaveProperty('sectionRollNumber');
    expect(await screen.findByText('Profile Redirected')).toBeInTheDocument();
  });

  it.each([
    ['save draft', '', 'SAVE_DRAFT', 'DRAFT', /save draft/i, 'Student draft saved successfully'],
    ['register', '', 'REGISTER', 'ADMITTED', /^register student$/i, 'Student registered successfully'],
    ['complete draft', '?studentId=501&draftEnrollmentId=601', 'REGISTER', 'ADMITTED',
      /^register student$/i, 'Student registration completed successfully'],
    ['additional enrollment', '?studentId=501', 'REGISTER', 'ADMITTED',
      /^register student$/i, 'Additional course enrollment created successfully'],
  ] as const)('confirms %s on the persisted profile', async (_name, query, mode, status, button, message) => {
    const draft = { ...sampleProfile.enrollments[0], lifecycleStatus: 'DRAFT' as const };
    const enrollment = { ...draft, lifecycleStatus: status };
    const resultProfile: StudentProfileResponse = { ...sampleProfile, enrollments: [enrollment] };
    vi.mocked(studentService.getProfile).mockResolvedValue({ ...sampleProfile, enrollments: [draft] });
    vi.mocked(studentService.submitRegistration).mockImplementationOnce(async () => {
      vi.mocked(studentService.getProfile).mockResolvedValue(resultProfile);
      return { student: resultProfile, enrollment, semesterEnrollment: null };
    });
    renderRegistration(query);
    const breadcrumb = await screen.findByRole('navigation', { name: 'Breadcrumb' });
    const expectedCrumb = query.includes('draftEnrollmentId')
      ? 'Complete Draft'
      : query ? 'New Course Enrollment' : 'Register Student';
    expect(breadcrumb).toHaveTextContent(expectedCrumb);
    expect(breadcrumb.querySelector('a')).toHaveAttribute('href', '/college/students');
    if (query.includes('draftEnrollmentId')) {
      await waitFor(() => expect(screen.getByLabelText(/batch \*/i)).toHaveValue('201'));
    } else {
      if (query) await waitFor(() => expect(screen.getByPlaceholderText(/ayesha rahman/i)).toHaveValue(sampleProfile.fullName));
      await fillNewPlacement();
    }
    if (mode !== 'SAVE_DRAFT') await fillFinalFields();
    fireEvent.click(screen.getByRole('button', { name: button }));
    await screen.findByRole('heading', { name: 'Student Profile' });
    expect(Swal.fire).toHaveBeenCalledWith(expect.objectContaining({ icon: 'success', titleText: message }));
    expect(studentService.getProfile).toHaveBeenCalledWith(501);
    expect(studentService.submitRegistration).toHaveBeenCalledWith(expect.objectContaining({
      mode,
      existingStudentId: query ? 501 : null,
      draftEnrollmentId: query.includes('draftEnrollmentId') ? 601 : null,
    }));
    expect(screen.queryByRole('button', { name: /save draft/i })).not.toBeInTheDocument();
  });

  it('preserves form values on a genuine conflict and submits only once while pending', async () => {
    let rejectWrite = (_reason: Error) => {};
    vi.mocked(studentService.submitRegistration).mockImplementationOnce(() =>
      new Promise((_resolve, reject) => { rejectWrite = reject; })
    );
    renderRegistration();
    await fillNewPlacement();
    await fillFinalFields();
    const ticket = screen.getByLabelText(/hall ticket number/i);
    fireEvent.change(ticket, { target: { value: '0026ABC' } });
    const submit = screen.getByRole('button', { name: /register & enroll/i });
    fireEvent.click(submit);
    fireEvent.click(submit);
    await waitFor(() => expect(submit).toBeDisabled());
    expect(studentService.submitRegistration).toHaveBeenCalledTimes(1);
    rejectWrite(new ApiError('Hall Ticket is already assigned.', {
      status: 409, errorCode: 'HALL_TICKET_ALREADY_EXISTS',
    }));
    expect(await screen.findByText('Hall Ticket is already assigned.')).toBeInTheDocument();
    expect(ticket).toHaveValue('0026ABC');
    expect(submit).toBeEnabled();
  });

  it('blocks resubmission after an accepted response with an invalid body', async () => {
    vi.mocked(studentService.submitRegistration).mockRejectedValueOnce(
      new StudentResponseContractError('student registration', {
        code: 'custom', path: ['student', 'id'], message: 'Required',
      })
    );
    renderRegistration();
    await fillNewPlacement();
    await fillFinalFields();
    fireEvent.click(screen.getByRole('button', { name: /register & enroll/i }));
    expect(await screen.findByText(/verify the saved profile and enrollment/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /save draft/i })).toBeDisabled();
    expect(screen.getByRole('button', { name: /^register student$/i })).toBeDisabled();
    expect(screen.getByRole('button', { name: /register & enroll/i })).toBeDisabled();
    expect(studentService.submitRegistration).toHaveBeenCalledTimes(1);
  });

  it('ignores invalid preview scopes and clears selected electives when the semester changes', async () => {
    vi.mocked(studentService.previewSemesterAllocation).mockImplementation(async (_batch, semester) =>
      ({ ...samplePreview, semesterNumber: semester })
    );
    vi.mocked(studentService.getProfile).mockResolvedValue(sampleProfile);
    vi.mocked(studentService.submitRegistration).mockResolvedValueOnce({
      student: sampleProfile, enrollment: sampleProfile.enrollments[0], semesterEnrollment: null,
    });
    renderRegistration();
    expect(studentService.previewSemesterAllocation).not.toHaveBeenCalled();
    await fillNewPlacement();
    await fillFinalFields();
    await screen.findByText(/Cloud Basics/i);
    fireEvent.click(screen.getByRole('checkbox'));
    const startingSemester = screen.getByLabelText(/starting semester/i);
    fireEvent.change(startingSemester, { target: { value: '0' } });
    expect(screen.getByText(/select a starting semester within/i)).toBeInTheDocument();
    expect(studentService.previewSemesterAllocation).not.toHaveBeenCalledWith(201, 0);
    fireEvent.change(startingSemester, { target: { value: '3' } });
    await screen.findByText(/Cloud Basics/i);
    expect(screen.getByText(/senior entry starts this enrollment in semester 3/i)).toBeInTheDocument();
    expect(studentService.previewSemesterAllocation).toHaveBeenCalledWith(201, 3);
    expect(screen.getByRole('checkbox')).not.toBeChecked();
    fireEvent.click(screen.getByRole('button', { name: /register & enroll/i }));
    await waitFor(() => expect(studentService.submitRegistration).toHaveBeenCalledWith(expect.objectContaining({
      startingSemesterNumber: 3, selectedElectiveCurriculumSubjectIds: [],
    })));
    await screen.findByRole('heading', { name: 'Student Profile' });
    expect(Swal.fire).toHaveBeenCalledWith(expect.objectContaining({
      icon: 'success', titleText: 'Student registered and enrolled successfully',
    }));
  });

  it('uses one form and requires an explicit mode, with permissive Draft and final-field validation', async () => {
    renderRegistration();
    await fillNewPlacement();
    const form = screen.getByRole('form', { name: 'Student registration' });
    expect(document.querySelectorAll('form')).toHaveLength(1);
    expect(form).toContainElement(screen.getByLabelText(/guardian mobile/i));
    expect(fireEvent.keyDown(screen.getByLabelText(/hall ticket number/i), { key: 'Enter', cancelable: true })).toBe(false);
    fireEvent.submit(form);
    expect(studentService.submitRegistration).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole('button', { name: /^register student$/i }));
    expect(screen.getByRole('alert')).toHaveTextContent(/Hall Ticket Number/);
    expect(studentService.submitRegistration).not.toHaveBeenCalled();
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
    expect(screen.getByText(/roll no\.: 1/i)).toBeInTheDocument();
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
