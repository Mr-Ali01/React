import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { create } from 'zustand';
import { isApiError } from '@/services/api';
import { centralAcademicService } from '@/services/centralAcademicService';
import { queryKeys } from '@/services/queryKeys';
import { useAuthStore } from '@/stores/authStore';
import type { CurriculumVersionRequest, UpdateAcademicStatusRequest } from '@/types/academic';
import type {
  ApproveCentralSubjectRequest,
  AssociateUniversityCourseRequest,
  AuthorizeDeviationRequest,
  CentralCourseListParams,
  CentralCourseResponse,
  CentralCurriculumDetailResponse,
  CentralSubjectListParams,
  CentralSubjectRequestListParams,
  CloneCentralCurriculumRequest,
  CreateCentralCourseRequest,
  CreateCentralCurriculumRequest,
  CreateCentralCurriculumSubjectRequest,
  CreateCentralElectiveGroupRequest,
  CreateCentralSemesterRequest,
  CreateCentralSubjectRequest,
  CreateUniversityRequest,
  MatchCentralSubjectRequest,
  ReconcileCollegeUniversityRequest,
  RejectCentralSubjectRequest,
  UniversityListParams,
  UpdateCentralCourseRequest,
  UpdateCentralCurriculumRequest,
  UpdateCentralCurriculumSubjectRequest,
  UpdateCentralElectiveGroupRequest,
  UpdateCentralSemesterRequest,
  UpdateCentralSubjectRequest,
  UpdateUniversityCourseAssociationRequest,
  UpdateUniversityRequest,
} from '@/types/centralAcademic';

interface CentralCurriculumLockState {
  lockedCurricula: Record<number, number>;
  staleRefreshFailedCurricula: Record<number, boolean>;
  acquire: (curriculumId: number, authGeneration?: number) => boolean;
  release: (curriculumId: number, authGeneration?: number) => void;
  markRefreshFailed: (curriculumId: number) => void;
  clearRefreshFailed: (curriculumId: number) => void;
  resetAll: () => void;
}

export const useCentralCurriculumLockStore = create<CentralCurriculumLockState>((set, get) => ({
  lockedCurricula: {},
  staleRefreshFailedCurricula: {},
  acquire: (curriculumId: number, authGeneration?: number) => {
    if (get().lockedCurricula[curriculumId]) return false;
    const gen = authGeneration ?? useAuthStore.getState().authGeneration;
    set((state) => ({
      lockedCurricula: { ...state.lockedCurricula, [curriculumId]: gen },
    }));
    return true;
  },
  release: (curriculumId: number, authGeneration?: number) => {
    set((state) => {
      const ownerGen = state.lockedCurricula[curriculumId];
      if (ownerGen === undefined) return state;
      if (authGeneration !== undefined && ownerGen !== authGeneration) return state;
      const next = { ...state.lockedCurricula };
      delete next[curriculumId];
      return { lockedCurricula: next };
    });
  },
  markRefreshFailed: (curriculumId: number) => {
    set((state) => ({
      staleRefreshFailedCurricula: { ...state.staleRefreshFailedCurricula, [curriculumId]: true },
    }));
  },
  clearRefreshFailed: (curriculumId: number) => {
    set((state) => {
      if (!state.staleRefreshFailedCurricula[curriculumId]) return state;
      const next = { ...state.staleRefreshFailedCurricula };
      delete next[curriculumId];
      return { staleRefreshFailedCurricula: next };
    });
  },
  resetAll: () => set({ lockedCurricula: {}, staleRefreshFailedCurricula: {} }),
}));

export const useIsCentralCurriculumMutating = (curriculumId?: number | null) =>
  useCentralCurriculumLockStore((s) =>
    curriculumId ? Boolean(s.lockedCurricula[curriculumId]) : false
  );

export const useCentralCurriculumRefreshFailed = (curriculumId?: number | null) =>
  useCentralCurriculumLockStore((s) =>
    curriculumId ? Boolean(s.staleRefreshFailedCurricula[curriculumId]) : false
  );

export function isStaleCentralVersionConflict(error: unknown): boolean {
  return (
    isApiError(error) &&
    error.status === 409 &&
    (error.errorCode === 'STALE_ACADEMIC_VERSION' ||
      error.errorCode === 'STALE_CURRICULUM_VERSION')
  );
}

const isSameSuperAdminAuthContext = (capturedGen: number): boolean => {
  const state = useAuthStore.getState();
  return (
    state.authGeneration === capturedGen &&
    state.isAuthenticated &&
    state.user?.role === 'SUPER_ADMIN'
  );
};

const runGuardedSuperAdminQuery = async <T>(
  capturedGen: number,
  fn: () => Promise<T>
): Promise<T> => {
  const res = await fn();
  if (!isSameSuperAdminAuthContext(capturedGen)) {
    throw new Error('AUTH_CONTEXT_CHANGED');
  }
  return res;
};

const runGuardedSuperAdminMutation = async <T>(
  fn: () => Promise<T>,
  onSameContext: (res: T) => Promise<void>
): Promise<T> => {
  const capturedGen = useAuthStore.getState().authGeneration;
  const res = await fn();
  if (!isSameSuperAdminAuthContext(capturedGen)) {
    throw new Error('AUTH_CONTEXT_CHANGED');
  }
  await onSameContext(res);
  return res;
};

const useSuperAdminQueryAccess = () => {
  const enabled = useAuthStore(
    (s) => s.isAuthenticated && s.user?.role === 'SUPER_ADMIN'
  );
  const authGeneration = useAuthStore((s) => s.authGeneration);
  return { enabled, authGeneration };
};

// ==========================================
// Universities (A1, A2)
// ==========================================
export function useUniversities(params: UniversityListParams = {}, enabled = true) {
  const { enabled: isSuperAdmin, authGeneration } = useSuperAdminQueryAccess();
  return useQuery({
    queryKey: queryKeys.centralAcademic.universities(params),
    queryFn: () =>
      runGuardedSuperAdminQuery(authGeneration, () =>
        centralAcademicService.listUniversities(params)
      ),
    enabled: isSuperAdmin && enabled,
  });
}

export function useUniversityDetail(id: number, enabled = true) {
  const { enabled: isSuperAdmin, authGeneration } = useSuperAdminQueryAccess();
  return useQuery({
    queryKey: queryKeys.centralAcademic.universityDetail(id),
    queryFn: () =>
      runGuardedSuperAdminQuery(authGeneration, () => centralAcademicService.getUniversity(id)),
    enabled: isSuperAdmin && enabled && id > 0,
  });
}

export function useCreateUniversity() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: CreateUniversityRequest) =>
      runGuardedSuperAdminMutation(
        () => centralAcademicService.createUniversity(payload),
        async () => {
          await queryClient.invalidateQueries({
            queryKey: queryKeys.centralAcademic.universitiesRoot(),
          });
        }
      ),
  });
}

export function useUpdateUniversity() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: UpdateUniversityRequest }) =>
      runGuardedSuperAdminMutation(
        () => centralAcademicService.updateUniversity(id, payload),
        async (updated) => {
          queryClient.setQueryData(queryKeys.centralAcademic.universityDetail(updated.id), updated);
          await queryClient.invalidateQueries({
            queryKey: queryKeys.centralAcademic.universitiesRoot(),
          });
        }
      ),
  });
}

export function useUpdateUniversityStatus() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: UpdateAcademicStatusRequest }) =>
      runGuardedSuperAdminMutation(
        () => centralAcademicService.updateUniversityStatus(id, payload),
        async (updated) => {
          queryClient.setQueryData(queryKeys.centralAcademic.universityDetail(updated.id), updated);
          await queryClient.invalidateQueries({
            queryKey: queryKeys.centralAcademic.universitiesRoot(),
          });
        }
      ),
  });
}

// ==========================================
// Affiliation Reconciliation (A7)
// ==========================================
export function useReconcileCollegeUniversity() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({
      collegeId,
      payload,
    }: {
      collegeId: number;
      payload: ReconcileCollegeUniversityRequest;
    }) =>
      runGuardedSuperAdminMutation(
        () => centralAcademicService.reconcileCollegeUniversity(collegeId, payload),
        async () => {
          await queryClient.invalidateQueries({
            queryKey: queryKeys.colleges.detail(collegeId),
          });
          await queryClient.invalidateQueries({
            queryKey: queryKeys.colleges.listRoot(),
          });
        }
      ),
  });
}

// ==========================================
// Central Courses (A3, A4)
// ==========================================
export function useCentralCourses(params: CentralCourseListParams = {}, enabled = true) {
  const { enabled: isSuperAdmin, authGeneration } = useSuperAdminQueryAccess();
  return useQuery({
    queryKey: queryKeys.centralAcademic.courses(params),
    queryFn: () =>
      runGuardedSuperAdminQuery(authGeneration, () =>
        centralAcademicService.listCentralCourses(params)
      ),
    enabled: isSuperAdmin && enabled,
  });
}

export function useCentralCourseById(courseId: number, enabled = true) {
  const { enabled: isSuperAdmin, authGeneration } = useSuperAdminQueryAccess();
  return useQuery<CentralCourseResponse | null>({
    queryKey: [...queryKeys.centralAcademic.coursesRoot(), 'by-id', courseId] as const,
    queryFn: () =>
      runGuardedSuperAdminQuery(authGeneration, () =>
        centralAcademicService.getCentralCourse(courseId)
      ),
    enabled: isSuperAdmin && enabled && courseId > 0,
  });
}

export function useUniversityCourses(universityId: number, enabled = true) {
  const { enabled: isSuperAdmin, authGeneration } = useSuperAdminQueryAccess();
  return useQuery({
    queryKey: [...queryKeys.centralAcademic.universitiesRoot(), universityId, 'courses'] as const,
    queryFn: () =>
      runGuardedSuperAdminQuery(authGeneration, () =>
        centralAcademicService.listUniversityCourses(universityId)
      ),
    enabled: isSuperAdmin && enabled && universityId > 0,
  });
}

export function useAssociateUniversityCourse(universityId: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: AssociateUniversityCourseRequest) =>
      runGuardedSuperAdminMutation(
        () => centralAcademicService.associateUniversityCourse(universityId, payload),
        async () => {
          await queryClient.invalidateQueries({
            queryKey: queryKeys.centralAcademic.universitiesRoot(),
          });
          await queryClient.invalidateQueries({
            queryKey: queryKeys.centralAcademic.coursesRoot(),
          });
        }
      ),
  });
}

export function useUpdateUniversityCourseAssociation(universityId: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({
      associationId,
      payload,
    }: {
      associationId: number;
      payload: UpdateUniversityCourseAssociationRequest;
    }) =>
      runGuardedSuperAdminMutation(
        () =>
          centralAcademicService.updateUniversityCourseAssociation(
            universityId,
            associationId,
            payload
          ),
        async () => {
          await queryClient.invalidateQueries({
            queryKey: queryKeys.centralAcademic.universitiesRoot(),
          });
        }
      ),
  });
}

export function useRemoveUniversityCourseAssociation(universityId: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (associationId: number) =>
      runGuardedSuperAdminMutation(
        () => centralAcademicService.removeUniversityCourseAssociation(universityId, associationId),
        async () => {
          await queryClient.invalidateQueries({
            queryKey: queryKeys.centralAcademic.universitiesRoot(),
          });
        }
      ),
  });
}

export function useCreateCentralCourse() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: CreateCentralCourseRequest) =>
      runGuardedSuperAdminMutation(
        () => centralAcademicService.createCentralCourse(payload),
        async () => {
          await queryClient.invalidateQueries({
            queryKey: queryKeys.centralAcademic.coursesRoot(),
          });
        }
      ),
  });
}

export function useUpdateCentralCourse() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: UpdateCentralCourseRequest }) =>
      runGuardedSuperAdminMutation(
        () => centralAcademicService.updateCentralCourse(id, payload),
        async () => {
          await queryClient.invalidateQueries({
            queryKey: queryKeys.centralAcademic.coursesRoot(),
          });
        }
      ),
  });
}

export function useUpdateCentralCourseStatus() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: UpdateAcademicStatusRequest }) =>
      runGuardedSuperAdminMutation(
        () => centralAcademicService.updateCentralCourseStatus(id, payload),
        async () => {
          await queryClient.invalidateQueries({
            queryKey: queryKeys.centralAcademic.coursesRoot(),
          });
        }
      ),
  });
}

export function useDeleteCentralCourse() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, expectedVersion }: { id: number; expectedVersion: number }) =>
      runGuardedSuperAdminMutation(
        () => centralAcademicService.deleteCentralCourse(id, expectedVersion),
        async () => {
          await queryClient.invalidateQueries({
            queryKey: queryKeys.centralAcademic.coursesRoot(),
          });
        }
      ),
  });
}

// ==========================================
// Central Subjects (A6)
// ==========================================
export function useCentralSubjects(params: CentralSubjectListParams = {}, enabled = true) {
  const { enabled: isSuperAdmin, authGeneration } = useSuperAdminQueryAccess();
  return useQuery({
    queryKey: queryKeys.centralAcademic.subjects(params),
    queryFn: () =>
      runGuardedSuperAdminQuery(authGeneration, () =>
        centralAcademicService.listCentralSubjects(params)
      ),
    enabled: isSuperAdmin && enabled,
  });
}

export function useCreateCentralSubject() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: CreateCentralSubjectRequest) =>
      runGuardedSuperAdminMutation(
        () => centralAcademicService.createCentralSubject(payload),
        async () => {
          await queryClient.invalidateQueries({
            queryKey: queryKeys.centralAcademic.subjectsRoot(),
          });
        }
      ),
  });
}

export function useUpdateCentralSubject() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: UpdateCentralSubjectRequest }) =>
      runGuardedSuperAdminMutation(
        () => centralAcademicService.updateCentralSubject(id, payload),
        async () => {
          await queryClient.invalidateQueries({
            queryKey: queryKeys.centralAcademic.subjectsRoot(),
          });
        }
      ),
  });
}

export function useUpdateCentralSubjectStatus() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: UpdateAcademicStatusRequest }) =>
      runGuardedSuperAdminMutation(
        () => centralAcademicService.updateCentralSubjectStatus(id, payload),
        async () => {
          await queryClient.invalidateQueries({
            queryKey: queryKeys.centralAcademic.subjectsRoot(),
          });
        }
      ),
  });
}

// ==========================================
// Central Curricula & Builder (A4, A5)
// ==========================================
export function useCentralCurricula(centralCourseId: number, enabled = true) {
  const { enabled: isSuperAdmin, authGeneration } = useSuperAdminQueryAccess();
  return useQuery({
    queryKey: queryKeys.centralAcademic.courseCurricula(centralCourseId),
    queryFn: () =>
      runGuardedSuperAdminQuery(authGeneration, () =>
        centralAcademicService.listCentralCurricula(centralCourseId)
      ),
    enabled: isSuperAdmin && enabled && centralCourseId > 0,
  });
}

export function useCentralCurriculumDetail(curriculumId: number, enabled = true) {
  const { enabled: isSuperAdmin, authGeneration } = useSuperAdminQueryAccess();
  return useQuery({
    queryKey: queryKeys.centralAcademic.curriculumDetail(curriculumId),
    queryFn: () =>
      runGuardedSuperAdminQuery(authGeneration, () =>
        centralAcademicService.getCentralCurriculumDetail(curriculumId)
      ),
    enabled: isSuperAdmin && enabled && curriculumId > 0,
  });
}

function useLockedCentralCurriculumMutation<TArgs>(
  curriculumId: number,
  mutator: (args: TArgs) => Promise<CentralCurriculumDetailResponse>
) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (args: TArgs) => {
      const authGen = useAuthStore.getState().authGeneration;
      const acquired = useCentralCurriculumLockStore.getState().acquire(curriculumId, authGen);
      if (!acquired) {
        throw new Error('Another mutation is currently in progress for this curriculum.');
      }
      try {
        const updated = await mutator(args);
        if (!isSameSuperAdminAuthContext(authGen)) {
          throw new Error('AUTH_CONTEXT_CHANGED');
        }
        useCentralCurriculumLockStore.getState().clearRefreshFailed(updated.id);
        queryClient.setQueryData(queryKeys.centralAcademic.curriculumDetail(updated.id), updated);
        await queryClient.invalidateQueries({
          queryKey: queryKeys.centralAcademic.courseCurricula(updated.centralCourseId),
        });
        await queryClient.invalidateQueries({
          queryKey: queryKeys.centralAcademic.coursesRoot(),
        });
        return updated;
      } finally {
        useCentralCurriculumLockStore.getState().release(curriculumId, authGen);
      }
    },
  });
}

export function useCreateCentralCurriculum(centralCourseId: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: CreateCentralCurriculumRequest) =>
      runGuardedSuperAdminMutation(
        () => centralAcademicService.createCentralCurriculum(centralCourseId, payload),
        async (created) => {
          queryClient.setQueryData(queryKeys.centralAcademic.curriculumDetail(created.id), created);
          await queryClient.invalidateQueries({
            queryKey: queryKeys.centralAcademic.courseCurricula(centralCourseId),
          });
        }
      ),
  });
}

export function useAddCentralSemester(curriculumId: number) {
  return useLockedCentralCurriculumMutation(curriculumId, (payload: CreateCentralSemesterRequest) =>
    centralAcademicService.addCentralSemester(curriculumId, payload)
  );
}

export function useAddCentralElectiveGroup(curriculumId: number) {
  return useLockedCentralCurriculumMutation(
    curriculumId,
    ({
      semesterId,
      payload,
    }: {
      semesterId: number;
      payload: CreateCentralElectiveGroupRequest;
    }) => centralAcademicService.addCentralElectiveGroup(curriculumId, semesterId, payload)
  );
}

export function useAssignCentralSubject(curriculumId: number) {
  return useLockedCentralCurriculumMutation(
    curriculumId,
    ({
      semesterId,
      payload,
    }: {
      semesterId: number;
      payload: CreateCentralCurriculumSubjectRequest;
    }) => centralAcademicService.assignCentralSubject(curriculumId, semesterId, payload)
  );
}

export function useVerifyCentralCurriculum(curriculumId: number) {
  return useLockedCentralCurriculumMutation(curriculumId, (payload: CurriculumVersionRequest) =>
    centralAcademicService.verifyCentralCurriculum(curriculumId, payload)
  );
}

export function usePublishCentralCurriculum(curriculumId: number) {
  return useLockedCentralCurriculumMutation(curriculumId, (payload: CurriculumVersionRequest) =>
    centralAcademicService.publishCentralCurriculum(curriculumId, payload)
  );
}

export function useArchiveCentralCurriculum(curriculumId: number) {
  return useLockedCentralCurriculumMutation(curriculumId, (payload: CurriculumVersionRequest) =>
    centralAcademicService.archiveCentralCurriculum(curriculumId, payload)
  );
}

export function useMarkCentralCurriculumAsDefault(curriculumId: number) {
  return useLockedCentralCurriculumMutation(curriculumId, (payload: CurriculumVersionRequest) =>
    centralAcademicService.markCentralCurriculumAsDefault(curriculumId, payload)
  );
}

export function useUpdateCentralCurriculum(curriculumId: number) {
  return useLockedCentralCurriculumMutation(curriculumId, (payload: UpdateCentralCurriculumRequest) =>
    centralAcademicService.updateCentralCurriculum(curriculumId, payload)
  );
}

export function useDeleteDraftCentralCurriculum(centralCourseId: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, expectedVersion }: { id: number; expectedVersion: number }) =>
      runGuardedSuperAdminMutation(
        () => centralAcademicService.deleteDraftCentralCurriculum(id, expectedVersion),
        async () => {
          await queryClient.invalidateQueries({
            queryKey: queryKeys.centralAcademic.courseCurricula(centralCourseId),
          });
          await queryClient.invalidateQueries({
            queryKey: queryKeys.centralAcademic.coursesRoot(),
          });
        }
      ),
  });
}

export function useCloneCentralCurriculum(centralCourseId: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({
      curriculumId,
      payload,
    }: {
      curriculumId: number;
      payload: CloneCentralCurriculumRequest;
    }) =>
      runGuardedSuperAdminMutation(
        () => centralAcademicService.cloneCentralCurriculum(curriculumId, payload),
        async (cloned) => {
          queryClient.setQueryData(queryKeys.centralAcademic.curriculumDetail(cloned.id), cloned);
          await queryClient.invalidateQueries({
            queryKey: queryKeys.centralAcademic.courseCurricula(centralCourseId),
          });
        }
      ),
  });
}

export function useUpdateCentralSemester(curriculumId: number) {
  return useLockedCentralCurriculumMutation(
    curriculumId,
    ({ semesterId, payload }: { semesterId: number; payload: UpdateCentralSemesterRequest }) =>
      centralAcademicService.updateCentralSemester(curriculumId, semesterId, payload)
  );
}

export function useDeleteCentralSemester(curriculumId: number) {
  return useLockedCentralCurriculumMutation(
    curriculumId,
    ({ semesterId, expectedCurriculumVersion }: { semesterId: number; expectedCurriculumVersion: number }) =>
      centralAcademicService.deleteCentralSemester(curriculumId, semesterId, expectedCurriculumVersion)
  );
}

export function useUpdateCentralElectiveGroup(curriculumId: number) {
  return useLockedCentralCurriculumMutation(
    curriculumId,
    ({
      semesterId,
      groupId,
      payload,
    }: {
      semesterId: number;
      groupId: number;
      payload: UpdateCentralElectiveGroupRequest;
    }) => centralAcademicService.updateCentralElectiveGroup(curriculumId, semesterId, groupId, payload)
  );
}

export function useDeleteCentralElectiveGroup(curriculumId: number) {
  return useLockedCentralCurriculumMutation(
    curriculumId,
    ({
      semesterId,
      groupId,
      expectedCurriculumVersion,
    }: {
      semesterId: number;
      groupId: number;
      expectedCurriculumVersion: number;
    }) =>
      centralAcademicService.deleteCentralElectiveGroup(
        curriculumId,
        semesterId,
        groupId,
        expectedCurriculumVersion
      )
  );
}

export function useUpdateCentralAssignment(curriculumId: number) {
  return useLockedCentralCurriculumMutation(
    curriculumId,
    ({
      semesterId,
      assignmentId,
      payload,
    }: {
      semesterId: number;
      assignmentId: number;
      payload: UpdateCentralCurriculumSubjectRequest;
    }) =>
      centralAcademicService.updateCentralAssignment(curriculumId, semesterId, assignmentId, payload)
  );
}

export function useRemoveCentralAssignment(curriculumId: number) {
  return useLockedCentralCurriculumMutation(
    curriculumId,
    ({
      semesterId,
      assignmentId,
      expectedCurriculumVersion,
    }: {
      semesterId: number;
      assignmentId: number;
      expectedCurriculumVersion: number;
    }) =>
      centralAcademicService.removeCentralAssignment(
        curriculumId,
        semesterId,
        assignmentId,
        expectedCurriculumVersion
      )
  );
}

// ==========================================
// Academic Deviations (A8)
// ==========================================
export function useCollegeDeviationCurricula(collegeId: number, enabled = true) {
  const { enabled: isSuperAdmin, authGeneration } = useSuperAdminQueryAccess();
  return useQuery({
    queryKey: queryKeys.centralAcademic.deviationCurricula(collegeId),
    queryFn: () =>
      runGuardedSuperAdminQuery(authGeneration, () =>
        centralAcademicService.listCollegeDeviationCurricula(collegeId, 'DRAFT')
      ),
    enabled: isSuperAdmin && enabled && collegeId > 0,
  });
}

export function useCollegeDeviationSubjects(
  collegeId: number,
  curriculumId: number,
  enabled = true
) {
  const { enabled: isSuperAdmin, authGeneration } = useSuperAdminQueryAccess();
  return useQuery({
    queryKey: queryKeys.centralAcademic.deviationSubjects(collegeId, curriculumId),
    queryFn: () =>
      runGuardedSuperAdminQuery(authGeneration, () =>
        centralAcademicService.listCollegeDeviationSubjects(collegeId, curriculumId)
      ),
    enabled: isSuperAdmin && enabled && collegeId > 0 && curriculumId > 0,
  });
}

export function useDeviations(collegeId: number, curriculumId: number, enabled = true) {
  const { enabled: isSuperAdmin, authGeneration } = useSuperAdminQueryAccess();
  return useQuery({
    queryKey: queryKeys.centralAcademic.deviations(collegeId, curriculumId),
    queryFn: () =>
      runGuardedSuperAdminQuery(authGeneration, () =>
        centralAcademicService.listDeviations(collegeId, curriculumId)
      ),
    enabled: isSuperAdmin && enabled && collegeId > 0 && curriculumId > 0,
  });
}

export function useAuthorizeDeviation(collegeId: number, curriculumId: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: AuthorizeDeviationRequest) =>
      runGuardedSuperAdminMutation(
        () => centralAcademicService.authorizeDeviation(collegeId, curriculumId, payload),
        async () => {
          await queryClient.invalidateQueries({
            queryKey: queryKeys.centralAcademic.deviations(collegeId, curriculumId),
          });
        }
      ),
  });
}

export function useCentralSubjectRequests(params: CentralSubjectRequestListParams) {
  const { enabled: isSuperAdmin, authGeneration } = useSuperAdminQueryAccess();
  return useQuery({
    queryKey: ['centralAcademic', 'subjectRequests', params],
    queryFn: () =>
      runGuardedSuperAdminQuery(authGeneration, () =>
        centralAcademicService.listSubjectRequests(params)
      ),
    enabled: isSuperAdmin,
  });
}

export function usePendingSubjectRequestCount() {
  const { enabled: isSuperAdmin, authGeneration } = useSuperAdminQueryAccess();
  return useQuery({
    queryKey: ['centralAcademic', 'subjectRequests', 'pendingCount'],
    queryFn: () =>
      runGuardedSuperAdminQuery(authGeneration, () =>
        centralAcademicService.getPendingSubjectRequestCount()
      ),
    enabled: isSuperAdmin,
    staleTime: 30_000,
  });
}

export function useApproveCentralSubjectRequest() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: ApproveCentralSubjectRequest }) =>
      runGuardedSuperAdminMutation(
        () => centralAcademicService.approveSubjectRequest(id, payload),
        async () => {
          await Promise.all([
            queryClient.invalidateQueries({ queryKey: ['centralAcademic', 'subjectRequests'] }),
            queryClient.invalidateQueries({ queryKey: queryKeys.centralAcademic.subjectsRoot() }),
          ]);
        }
      ),
  });
}

export function useMatchCentralSubjectRequest() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: MatchCentralSubjectRequest }) =>
      runGuardedSuperAdminMutation(
        () => centralAcademicService.matchSubjectRequest(id, payload),
        async () => {
          await queryClient.invalidateQueries({ queryKey: ['centralAcademic', 'subjectRequests'] });
        }
      ),
  });
}

export function useRejectCentralSubjectRequest() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: RejectCentralSubjectRequest }) =>
      runGuardedSuperAdminMutation(
        () => centralAcademicService.rejectSubjectRequest(id, payload),
        async () => {
          await queryClient.invalidateQueries({ queryKey: ['centralAcademic', 'subjectRequests'] });
        }
      ),
  });
}
