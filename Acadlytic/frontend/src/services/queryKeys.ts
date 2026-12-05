import type { CollegeListParams, ReviewQueueParams } from '@/types';
import type { CourseListParams, SubjectListParams } from '@/types/academic';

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
  },
};

