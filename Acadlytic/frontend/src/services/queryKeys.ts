import type { CollegeListParams, ReviewQueueParams } from '@/types';
import type { CourseListParams, SubjectListParams } from '@/types/academic';
import type { AcademicYearListParams } from '@/types/academicYears';
import type {
  BatchSectionListParams,
  CourseBatchListParams,
  MentorListParams,
} from '@/types/batchSectionMentor';
import type {
  LifecycleRecordsListParams,
  StudentDirectoryListParams,
} from '@/types/students';
import type {
  CentralCourseListParams,
  CentralSubjectListParams,
  UniversityListParams,
} from '@/types/centralAcademic';

/**
 * Centralized TanStack Query Keys Factory.
 * Prevents key collision and provides consistent query invalidation patterns.
 */
export const queryKeys = {
  auth: {
    all: ['auth'] as const,
    currentUser: () => [...queryKeys.auth.all, 'currentUser'] as const,
    superAdminProfile: () => [...queryKeys.auth.all, 'superAdminProfile'] as const,
    collegeAccountProfile: () => [...queryKeys.auth.all, 'collegeAccountProfile'] as const,
    verifyEmail: () => [...queryKeys.auth.all, 'verifyEmail'] as const,
    resendVerification: () =>
      [...queryKeys.auth.all, 'resendVerification'] as const,
  },
  system: {
    all: ['system'] as const,
    health: () => [...queryKeys.system.all, 'health'] as const,
  },
  colleges: {
    all: ['colleges'] as const,
    listRoot: () => [...queryKeys.colleges.all, 'list'] as const,
    list: (params?: CollegeListParams) =>
      [...queryKeys.colleges.listRoot(), params] as const,
    detail: (id: number) => [...queryKeys.colleges.all, id] as const,
    ownProfile: () => [...queryKeys.colleges.all, 'ownProfile'] as const,
    dashboardSummary: () => [...queryKeys.colleges.all, 'dashboardSummary'] as const,
    registration: () => [...queryKeys.colleges.all, 'registration'] as const,
    publicUniversities: () => [...queryKeys.colleges.all, 'publicUniversities'] as const,
  },
  onboarding: {
    all: ['onboarding'] as const,
    myApplication: () => [...queryKeys.onboarding.all, 'myApplication'] as const,
    activeDocuments: () => [...queryKeys.onboarding.all, 'activeDocuments'] as const,
  },
  reviews: {
    all: ['reviews'] as const,
    queueRoot: () => [...queryKeys.reviews.all, 'queue'] as const,
    queue: (params?: ReviewQueueParams) =>
      [...queryKeys.reviews.queueRoot(), params] as const,
    detail: (collegeId: number) =>
      [...queryKeys.reviews.all, 'detail', collegeId] as const,
    documentHistory: (collegeId: number, documentId: number) =>
      [...queryKeys.reviews.detail(collegeId), 'documents', documentId, 'history'] as const,
  },
  academic: {
    all: ['academic'] as const,
    tenant: (collegeId: number | null | undefined) =>
      [...queryKeys.academic.all, collegeId ?? 'anonymous'] as const,
    summary: (collegeId: number | null | undefined) =>
      [...queryKeys.academic.tenant(collegeId), 'summary'] as const,
    coursesRoot: (collegeId: number | null | undefined) =>
      [...queryKeys.academic.tenant(collegeId), 'courses'] as const,
    courses: (collegeId: number | null | undefined, params?: CourseListParams) =>
      [...queryKeys.academic.coursesRoot(collegeId), params] as const,
    courseDetail: (collegeId: number | null | undefined, courseId: number) =>
      [...queryKeys.academic.tenant(collegeId), 'course', courseId] as const,
    curriculumDetail: (collegeId: number | null | undefined, curriculumId: number) =>
      [...queryKeys.academic.tenant(collegeId), 'curriculum', curriculumId] as const,
    subjectsRoot: (collegeId: number | null | undefined) =>
      [...queryKeys.academic.tenant(collegeId), 'subjects'] as const,
    subjects: (collegeId: number | null | undefined, params?: SubjectListParams) =>
      [...queryKeys.academic.subjectsRoot(collegeId), params] as const,
    centralCatalogRoot: (collegeId: number | null | undefined) =>
      [...queryKeys.academic.tenant(collegeId), 'centralCatalog'] as const,
    centralCatalog: (
      collegeId: number | null | undefined,
      params?: { search?: string; degreeType?: string; courseFamily?: string }
    ) => [...queryKeys.academic.centralCatalogRoot(collegeId), params] as const,
    centralCurriculumPreview: (collegeId: number | null | undefined, curriculumId: number) =>
      [...queryKeys.academic.centralCatalogRoot(collegeId), 'preview', curriculumId] as const,
    curriculumDeviations: (collegeId: number | null | undefined, curriculumId: number) =>
      [...queryKeys.academic.tenant(collegeId), 'curriculumDeviations', curriculumId] as const,
  },
  centralAcademic: {
    all: ['centralAcademic'] as const,
    universitiesRoot: () => [...queryKeys.centralAcademic.all, 'universities'] as const,
    universities: (params?: UniversityListParams) =>
      [...queryKeys.centralAcademic.universitiesRoot(), params] as const,
    universityDetail: (id: number) =>
      [...queryKeys.centralAcademic.universitiesRoot(), 'detail', id] as const,
    coursesRoot: () => [...queryKeys.centralAcademic.all, 'courses'] as const,
    courses: (params?: CentralCourseListParams) =>
      [...queryKeys.centralAcademic.coursesRoot(), params] as const,
    subjectsRoot: () => [...queryKeys.centralAcademic.all, 'subjects'] as const,
    subjects: (params?: CentralSubjectListParams) =>
      [...queryKeys.centralAcademic.subjectsRoot(), params] as const,
    courseCurricula: (centralCourseId: number) =>
      [...queryKeys.centralAcademic.all, 'courseCurricula', centralCourseId] as const,
    curriculumDetail: (curriculumId: number) =>
      [...queryKeys.centralAcademic.all, 'curriculum', curriculumId] as const,
    deviationCurricula: (collegeId: number) =>
      [...queryKeys.centralAcademic.all, 'deviationCurricula', collegeId] as const,
    deviationSubjects: (collegeId: number, curriculumId: number) =>
      [...queryKeys.centralAcademic.all, 'deviationSubjects', collegeId, curriculumId] as const,
    deviations: (collegeId: number, curriculumId: number) =>
      [...queryKeys.centralAcademic.all, 'deviations', collegeId, curriculumId] as const,
  },
  academicYears: {
    all: ['academicYears'] as const,
    tenant: (collegeId: number | null | undefined) =>
      [...queryKeys.academicYears.all, 'tenant', collegeId ?? 'anon'] as const,
    summary: (collegeId: number | null | undefined) =>
      [...queryKeys.academicYears.tenant(collegeId), 'summary'] as const,
    listRoot: (collegeId: number | null | undefined) =>
      [...queryKeys.academicYears.tenant(collegeId), 'list'] as const,
    list: (collegeId: number | null | undefined, params?: AcademicYearListParams) =>
      [...queryKeys.academicYears.listRoot(collegeId), params] as const,
    detail: (collegeId: number | null | undefined, academicYearId: number) =>
      [...queryKeys.academicYears.tenant(collegeId), 'detail', academicYearId] as const,
  },
  batchSectionMentor: {
    all: ['batchSectionMentor'] as const,
    tenant: (collegeId: number | null | undefined) =>
      [...queryKeys.batchSectionMentor.all, 'tenant', collegeId ?? 'anon'] as const,
    batchSummary: (collegeId: number | null | undefined) =>
      [...queryKeys.batchSectionMentor.tenant(collegeId), 'batchSummary'] as const,
    batches: (collegeId: number | null | undefined, params?: CourseBatchListParams) =>
      [...queryKeys.batchSectionMentor.tenant(collegeId), 'batches', params] as const,
    batchDetail: (collegeId: number | null | undefined, batchId: number) =>
      [...queryKeys.batchSectionMentor.tenant(collegeId), 'batch', batchId] as const,
    sections: (collegeId: number | null | undefined, params?: BatchSectionListParams) =>
      [...queryKeys.batchSectionMentor.tenant(collegeId), 'sections', params] as const,
    sectionDetail: (collegeId: number | null | undefined, sectionId: number) =>
      [...queryKeys.batchSectionMentor.tenant(collegeId), 'section', sectionId] as const,
    mentors: (collegeId: number | null | undefined, params?: MentorListParams) =>
      [...queryKeys.batchSectionMentor.tenant(collegeId), 'mentors', params] as const,
    sectionAllocations: (collegeId: number | null | undefined, sectionId: number) =>
      [...queryKeys.batchSectionMentor.tenant(collegeId), 'sectionAllocations', sectionId] as const,
  },
  students: {
    all: ['students'] as const,
    tenant: (collegeId: number | null | undefined) =>
      [...queryKeys.students.all, 'tenant', collegeId ?? 'anon'] as const,
    summary: (collegeId: number | null | undefined) =>
      [...queryKeys.students.tenant(collegeId), 'summary'] as const,
    list: (collegeId: number | null | undefined, params?: StudentDirectoryListParams) =>
      [...queryKeys.students.tenant(collegeId), 'list', params] as const,
    profile: (collegeId: number | null | undefined, studentId: number) =>
      [...queryKeys.students.tenant(collegeId), 'profile', studentId] as const,
    allocationPreview: (
      collegeId: number | null | undefined,
      batchId: number,
      semesterNumber: number
    ) => [...queryKeys.students.tenant(collegeId), 'allocationPreview', batchId, semesterNumber] as const,
    enrollmentSemesters: (collegeId: number | null | undefined, enrollmentId: number) =>
      [...queryKeys.students.tenant(collegeId), 'enrollmentSemesters', enrollmentId] as const,
    importMetadata: (collegeId: number | null | undefined) =>
      [...queryKeys.students.tenant(collegeId), 'importMetadata'] as const,
    importJobs: (collegeId: number | null | undefined) =>
      [...queryKeys.students.tenant(collegeId), 'importJobs'] as const,
    importJob: (collegeId: number | null | undefined, jobId: number) =>
      [...queryKeys.students.tenant(collegeId), 'importJob', jobId] as const,
    promotionPreview: (
      collegeId: number | null | undefined,
      params: Record<string, unknown>
    ) => [...queryKeys.students.tenant(collegeId), 'promotionPreview', params] as const,
    lifecycleSummary: (collegeId: number | null | undefined) =>
      [...queryKeys.students.tenant(collegeId), 'lifecycleSummary'] as const,
    lifecycleRecords: (
      collegeId: number | null | undefined,
      params?: LifecycleRecordsListParams
    ) => [...queryKeys.students.tenant(collegeId), 'lifecycleRecords', params] as const,
  },
};

