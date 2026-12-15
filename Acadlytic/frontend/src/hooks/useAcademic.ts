import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { create } from 'zustand';
import { isApiError } from '@/services/api';
import { academicService } from '@/services/academicService';
import { queryKeys } from '@/services/queryKeys';
import { useAuthStore } from '@/stores/authStore';
import type {
  AdoptCourseRequest,
  AdoptTemplateRequest,
  CentralCatalogListParams,
  CloneCurriculumRequest,
  CourseDetailResponse,
  CourseListParams,
  CreateCourseRequest,
  CreateCurriculumRequest,
  CreateCurriculumSubjectRequest,
  CreateElectiveGroupRequest,
  CreateSemesterRequest,
  CreateSubjectRequest,
  CurriculumDetailResponse,
  CurriculumMutationResponse,
  InlineCreateCurriculumSubjectRequest,
  InlineReplaceCurriculumSubjectRequest,
  SubjectListParams,
  UpdateAcademicStatusRequest,
  UpdateCourseRequest,
  UpdateCurriculumRequest,
  UpdateCurriculumSubjectRequest,
  UpdateElectiveGroupRequest,
  UpdateSemesterRequest,
  UpdateSubjectRequest,
} from '@/types/academic';

interface AcademicMutationLockState {
  lockedCurricula: Record<number, number>;
  staleRefreshFailedCurricula: Record<number, boolean>;
  acquire: (curriculumId: number, authGeneration?: number) => boolean;
  release: (curriculumId: number, authGeneration?: number) => void;
  markRefreshFailed: (curriculumId: number) => void;
  clearRefreshFailed: (curriculumId: number) => void;
  resetAll: () => void;
}

export class CurriculumRefreshError extends Error {
  readonly committedVersion: number;
  readonly causeError: unknown;

  constructor(committedVersion: number, causeError: unknown) {
    super(
      `Your change was saved (v${committedVersion}), but refreshing the latest curriculum failed. Refresh before making further edits.`
    );
    this.name = 'CurriculumRefreshError';
    this.committedVersion = committedVersion;
    this.causeError = causeError;
  }
  
}

export const isCurriculumRefreshError = (err: unknown): err is CurriculumRefreshError =>
  err instanceof CurriculumRefreshError;

export const useAcademicMutationLockStore = create<AcademicMutationLockState>((set, get) => ({
  lockedCurricula: {},
  staleRefreshFailedCurricula: {},
  acquire: (curriculumId: number, authGeneration?: number) => {
    if (get().lockedCurricula[curriculumId]) {
      return false;
    }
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

export const useIsCurriculumMutating = (curriculumId?: number | null) =>
  useAcademicMutationLockStore((s) =>
    curriculumId ? Boolean(s.lockedCurricula[curriculumId]) : false
  );

export const useCurriculumRefreshFailed = (curriculumId?: number | null) =>
  useAcademicMutationLockStore((s) =>
    curriculumId ? Boolean(s.staleRefreshFailedCurricula[curriculumId]) : false
  );

export function isStaleVersionConflict(error: unknown): boolean {
  return (
    isApiError(error) &&
    error.status === 409 &&
    (error.errorCode === 'STALE_ACADEMIC_VERSION' ||
      error.errorCode === 'STALE_CURRICULUM_VERSION')
  );
}

export class AcademicRefreshError extends Error {
  readonly committedResult: unknown;
  readonly causeError: unknown;

  constructor(message: string, committedResult: unknown, causeError: unknown) {
    super(message);
    this.name = 'AcademicRefreshError';
    this.committedResult = committedResult;
    this.causeError = causeError;
  }
}

export const isAcademicRefreshError = (err: unknown): err is AcademicRefreshError =>
  err instanceof AcademicRefreshError;

const ACADEMIC_ERROR_HINTS: Record<string, string> = {
  COLLEGE_UNIVERSITY_NOT_RECONCILED:
    'Your college is not yet reconciled to an official university. Contact Acadlytic support to complete university affiliation reconciliation.',
  AFFILIATION_RECONCILIATION_REQUIRED:
    'University affiliation reconciliation is required before adopting central courses.',
  CENTRAL_COURSE_ADOPTION_REQUIRED:
    'Adopt an eligible central course from your affiliated university before performing this action.',
  COLLEGE_COURSE_ADOPTION_REQUIRED:
    'Adopt a central course first before creating standalone subjects or labs.',
  CENTRAL_TEMPLATE_ADOPTION_REQUIRED:
    'Adopt an eligible verified central curriculum template for this course.',
  COURSE_ALREADY_ADOPTED:
    'This central course has already been adopted by your college. Manage its curriculum versions directly.',
  CENTRAL_COURSE_IDENTITY_LOCKED:
    'Official course code, degree level, and duration are locked for centrally adopted courses.',
  OFFICIAL_CURRICULUM_DURATION_LOCKED:
    'Semester duration is locked to the official central template for adopted curricula.',
  OFFICIAL_VALUE_LOCKED:
    'Official credits and marks cannot be modified without an active Super Admin deviation authorization.',
  MANDATORY_OFFICIAL_REQUIREMENT:
    'Mandatory official subject assignments and requirement types cannot be removed or downgraded.',
  UNSUPPORTED_OFFICIAL_DEVIATION:
    'This change is not eligible for deviation authorization.',
  LOCK_CONFLICT:
    'Another operation is currently modifying this academic record. Please refresh and try again.',
};

export function getAcademicErrorMessage(error: unknown, fallback = 'Operation failed.'): string {
  if (isApiError(error)) {
    if (error.message) return error.message;
    if (error.errorCode && ACADEMIC_ERROR_HINTS[error.errorCode]) {
      return ACADEMIC_ERROR_HINTS[error.errorCode];
    }
    return fallback;
  }
  if (error instanceof Error) {
    return error.message || fallback;
  }
  return fallback;
}

const isSameAuthContext = (collegeId: number | null, capturedGen: number): boolean => {
  const state = useAuthStore.getState();
  return state.authGeneration === capturedGen && state.user?.collegeId === collegeId;
};

const runGuardedQuery = async <T>(
  collegeId: number | null,
  capturedGen: number,
  fn: () => Promise<T>
): Promise<T> => {
  const res = await fn();
  if (!isSameAuthContext(collegeId, capturedGen)) {
    throw new Error('AUTH_CONTEXT_CHANGED');
  }
  return res;
};

const useAcademicAccess = () => {
  const user = useAuthStore((s) => s.user);
  const authGeneration = useAuthStore((s) => s.authGeneration);
  const collegeId = user?.collegeId ?? null;
  const enabled =
    Boolean(collegeId) &&
    (user?.role === 'COLLEGE_OWNER' || user?.role === 'COLLEGE_ADMIN') &&
    Boolean(user?.managementUnlocked);
  return { collegeId, enabled, authGeneration };
};

export const useAcademicSummary = () => {
  const { collegeId, enabled, authGeneration } = useAcademicAccess();
  return useQuery({
    queryKey: queryKeys.academic.summary(collegeId),
    queryFn: () => runGuardedQuery(collegeId, authGeneration, academicService.getSummary),
    enabled,
    staleTime: 30_000,
  });
};

export const useCourses = (params: CourseListParams) => {
  const { collegeId, enabled, authGeneration } = useAcademicAccess();
  return useQuery({
    queryKey: queryKeys.academic.courses(collegeId, params),
    queryFn: () => runGuardedQuery(collegeId, authGeneration, () => academicService.listCourses(params)),
    enabled,
  });
};

export const useCourseDetail = (courseId: number | null) => {
  const { collegeId, enabled, authGeneration } = useAcademicAccess();
  return useQuery({
    queryKey: queryKeys.academic.courseDetail(collegeId, courseId ?? 0),
    queryFn: () =>
      runGuardedQuery(collegeId, authGeneration, () =>
        academicService.getCourseDetail(courseId as number)
      ),
    enabled: enabled && Boolean(courseId && courseId > 0),
  });
};

export const useCurriculumDetail = (curriculumId: number | null) => {
  const { collegeId, enabled, authGeneration } = useAcademicAccess();
  return useQuery({
    queryKey: queryKeys.academic.curriculumDetail(collegeId, curriculumId ?? 0),
    queryFn: () =>
      runGuardedQuery(collegeId, authGeneration, () =>
        academicService.getCurriculumDetail(curriculumId as number)
      ),
    enabled: enabled && Boolean(curriculumId && curriculumId > 0),
  });
};

export const useSubjectsCatalog = (params: SubjectListParams) => {
  const { collegeId, enabled, authGeneration } = useAcademicAccess();
  return useQuery({
    queryKey: queryKeys.academic.subjects(collegeId, params),
    queryFn: () => runGuardedQuery(collegeId, authGeneration, () => academicService.listSubjects(params)),
    enabled,
  });
};

export const useCourseMutations = () => {
  const queryClient = useQueryClient();
  const { collegeId } = useAcademicAccess();

  const syncCourseDetail = async (detail: CourseDetailResponse, capturedGen: number) => {
    if (!isSameAuthContext(collegeId, capturedGen)) return;
    await queryClient.cancelQueries({
      queryKey: queryKeys.academic.courseDetail(collegeId, detail.id),
    });
    queryClient.setQueryData(queryKeys.academic.courseDetail(collegeId, detail.id), detail);
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: queryKeys.academic.coursesRoot(collegeId) }),
      queryClient.invalidateQueries({ queryKey: queryKeys.academic.summary(collegeId) }),
    ]);
  };

  const runCourseMutation = async <T>(
    fn: () => Promise<T>,
    onSameContext: (res: T, capturedGen: number) => Promise<void>
  ): Promise<T> => {
    const capturedGen = useAuthStore.getState().authGeneration;
    const res = await fn();
    if (!isSameAuthContext(collegeId, capturedGen)) {
      throw new Error('AUTH_CONTEXT_CHANGED');
    }
    await onSameContext(res, capturedGen);
    return res;
  };

  const createCourse = useMutation({
    mutationFn: (payload: CreateCourseRequest) =>
      runCourseMutation(() => academicService.createCourse(payload), syncCourseDetail),
  });

  const updateCourse = useMutation({
    mutationFn: ({ courseId, payload }: { courseId: number; payload: UpdateCourseRequest }) =>
      runCourseMutation(() => academicService.updateCourse(courseId, payload), syncCourseDetail),
  });

  const updateCourseStatus = useMutation({
    mutationFn: ({ courseId, payload }: { courseId: number; payload: UpdateAcademicStatusRequest }) =>
      runCourseMutation(() => academicService.updateCourseStatus(courseId, payload), syncCourseDetail),
  });

  const deleteCourse = useMutation({
    mutationFn: ({ courseId, expectedVersion }: { courseId: number; expectedVersion: number }) =>
      runCourseMutation(
        () => academicService.deleteCourse(courseId, expectedVersion),
        async () => {
          queryClient.removeQueries({
            queryKey: queryKeys.academic.courseDetail(collegeId, courseId),
          });
          await Promise.all([
            queryClient.invalidateQueries({ queryKey: queryKeys.academic.coursesRoot(collegeId) }),
            queryClient.invalidateQueries({ queryKey: queryKeys.academic.summary(collegeId) }),
          ]);
        }
      ),
  });

  return { createCourse, updateCourse, updateCourseStatus, deleteCourse };
};

export const useSubjectCatalogMutations = () => {
  const queryClient = useQueryClient();
  const { collegeId } = useAcademicAccess();

  const invalidateCatalog = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: queryKeys.academic.subjectsRoot(collegeId) }),
      queryClient.invalidateQueries({ queryKey: queryKeys.academic.summary(collegeId) }),
    ]);
  };

  const runSubjectMutation = async <T>(fn: () => Promise<T>): Promise<T> => {
    const capturedGen = useAuthStore.getState().authGeneration;
    const res = await fn();
    if (!isSameAuthContext(collegeId, capturedGen)) {
      throw new Error('AUTH_CONTEXT_CHANGED');
    }
    await invalidateCatalog();
    return res;
  };

  const createSubject = useMutation({
    mutationFn: (payload: CreateSubjectRequest) =>
      runSubjectMutation(() => academicService.createSubject(payload)),
  });

  const updateSubject = useMutation({
    mutationFn: ({ subjectId, payload }: { subjectId: number; payload: UpdateSubjectRequest }) =>
      runSubjectMutation(() => academicService.updateSubject(subjectId, payload)),
  });

  const updateSubjectStatus = useMutation({
    mutationFn: ({ subjectId, payload }: { subjectId: number; payload: UpdateAcademicStatusRequest }) =>
      runSubjectMutation(() => academicService.updateSubjectStatus(subjectId, payload)),
  });

  const deleteSubject = useMutation({
    mutationFn: ({ subjectId, expectedVersion }: { subjectId: number; expectedVersion: number }) =>
      runSubjectMutation(() => academicService.deleteSubject(subjectId, expectedVersion)),
  });

  return { createSubject, updateSubject, updateSubjectStatus, deleteSubject };
};

export const useCurriculumCoordinator = (curriculumId: number | null) => {
  const queryClient = useQueryClient();
  const { collegeId } = useAcademicAccess();
  const { acquire, release, markRefreshFailed, clearRefreshFailed } = useAcademicMutationLockStore();

  const runCoordinated = async <T>(
    targetCurriculumId: number,
    fn: (capturedGen: number) => Promise<T>
  ): Promise<T> => {
    const capturedGen = useAuthStore.getState().authGeneration;
    if (!acquire(targetCurriculumId, capturedGen)) {
      throw new Error('Another curriculum update is already in progress. Please wait.');
    }
    try {
      const result = await fn(capturedGen);
      if (!isSameAuthContext(collegeId, capturedGen)) {
        throw new Error('AUTH_CONTEXT_CHANGED');
      }
      return result;
    } finally {
      release(targetCurriculumId, capturedGen);
    }
  };

  const syncFullCurriculum = async (detail: CurriculumDetailResponse, capturedGen: number) => {
    if (!isSameAuthContext(collegeId, capturedGen)) return;
    clearRefreshFailed(detail.id);
    await queryClient.cancelQueries({
      queryKey: queryKeys.academic.curriculumDetail(collegeId, detail.id),
    });
    queryClient.setQueryData(queryKeys.academic.curriculumDetail(collegeId, detail.id), detail);
    await Promise.all([
      queryClient.invalidateQueries({
        queryKey: queryKeys.academic.courseDetail(collegeId, detail.courseId),
      }),
      queryClient.invalidateQueries({
        queryKey: queryKeys.academic.curriculumDeviations(collegeId, detail.id),
      }),
      queryClient.invalidateQueries({ queryKey: queryKeys.academic.summary(collegeId) }),
    ]);
  };

  /**
   * Partial CurriculumMutationResponse<T> never advances the cached curriculum version
   * ahead of the full tree: it invalidates and refetches the authoritative detail tree
   * while holding the curriculum lock, failing explicitly if refetch fails (IG-5.3-03, FV-02).
   */
  const syncPartialMutation = async <T>(res: CurriculumMutationResponse<T>, capturedGen: number) => {
    if (!isSameAuthContext(collegeId, capturedGen)) return;
    const detailKey = queryKeys.academic.curriculumDetail(collegeId, res.curriculumId);
    await queryClient.cancelQueries({ queryKey: detailKey });
    await queryClient.invalidateQueries({ queryKey: detailKey, refetchType: 'none' });
    try {
      await queryClient.refetchQueries({ queryKey: detailKey, type: 'active' }, { throwOnError: true });
      clearRefreshFailed(res.curriculumId);
    } catch (err) {
      markRefreshFailed(res.curriculumId);
      throw new CurriculumRefreshError(res.curriculumVersion, err);
    }
    await Promise.all([
      queryClient.invalidateQueries({
        queryKey: queryKeys.academic.curriculumDeviations(collegeId, res.curriculumId),
      }),
      queryClient.invalidateQueries({ queryKey: queryKeys.academic.summary(collegeId) }),
    ]);
  };

  const createCurriculum = useMutation({
    mutationFn: ({ courseId, payload }: { courseId: number; payload: CreateCurriculumRequest }) => {
      const capturedGen = useAuthStore.getState().authGeneration;
      return academicService.createCurriculum(courseId, payload).then(async (res) => {
        if (!isSameAuthContext(collegeId, capturedGen)) {
          throw new Error('AUTH_CONTEXT_CHANGED');
        }
        await syncFullCurriculum(res, capturedGen);
        return res;
      });
    },
  });

  const updateDraftCurriculum = useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: UpdateCurriculumRequest }) =>
      runCoordinated(id, async (capturedGen) => {
        const res = await academicService.updateDraftCurriculum(id, payload);
        await syncFullCurriculum(res, capturedGen);
        return res;
      }),
  });

  const cloneCurriculum = useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: CloneCurriculumRequest }) =>
      runCoordinated(id, async (capturedGen) => {
        const res = await academicService.cloneCurriculum(id, payload);
        await syncFullCurriculum(res, capturedGen);
        return res;
      }),
  });

  const refreshSnapshots = useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: { expectedCurriculumVersion: number } }) =>
      runCoordinated(id, async (capturedGen) => {
        const res = await academicService.refreshSnapshots(id, payload);
        await syncFullCurriculum(res, capturedGen);
        return res;
      }),
  });

  const publishCurriculum = useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: { expectedCurriculumVersion: number } }) =>
      runCoordinated(id, async (capturedGen) => {
        const res = await academicService.publishCurriculum(id, payload);
        await syncFullCurriculum(res, capturedGen);
        return res;
      }),
  });

  const reopenCurriculum = useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: { expectedCurriculumVersion: number } }) =>
      runCoordinated(id, async (capturedGen) => {
        const res = await academicService.reopenCurriculum(id, payload);
        await syncFullCurriculum(res, capturedGen);
        return res;
      }),
  });

  const archiveCurriculum = useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: { expectedCurriculumVersion: number } }) =>
      runCoordinated(id, async (capturedGen) => {
        const res = await academicService.archiveCurriculum(id, payload);
        await syncFullCurriculum(res, capturedGen);
        return res;
      }),
  });

  const deleteDraftCurriculum = useMutation({
    mutationFn: ({
      id,
      courseId,
      expectedCurriculumVersion,
    }: {
      id: number;
      courseId: number;
      expectedCurriculumVersion: number;
    }) =>
      runCoordinated(id, async (capturedGen) => {
        await academicService.deleteDraftCurriculum(id, expectedCurriculumVersion);
        if (!isSameAuthContext(collegeId, capturedGen)) return;
        queryClient.removeQueries({ queryKey: queryKeys.academic.curriculumDetail(collegeId, id) });
        await Promise.all([
          queryClient.invalidateQueries({ queryKey: queryKeys.academic.courseDetail(collegeId, courseId) }),
          queryClient.invalidateQueries({ queryKey: queryKeys.academic.summary(collegeId) }),
        ]);
      }),
  });

  const createSemester = useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: CreateSemesterRequest }) =>
      runCoordinated(id, async (capturedGen) => {
        const res = await academicService.createSemester(id, payload);
        await syncPartialMutation(res, capturedGen);
        return res;
      }),
  });

  const updateSemester = useMutation({
    mutationFn: ({
      id,
      semesterId,
      payload,
    }: {
      id: number;
      semesterId: number;
      payload: UpdateSemesterRequest;
    }) =>
      runCoordinated(id, async (capturedGen) => {
        const res = await academicService.updateSemester(id, semesterId, payload);
        await syncPartialMutation(res, capturedGen);
        return res;
      }),
  });

  const deleteSemester = useMutation({
    mutationFn: ({
      id,
      semesterId,
      expectedCurriculumVersion,
      expectedVersion,
    }: {
      id: number;
      semesterId: number;
      expectedCurriculumVersion: number;
      expectedVersion: number;
    }) =>
      runCoordinated(id, async (capturedGen) => {
        const res = await academicService.deleteSemester(
          id,
          semesterId,
          expectedCurriculumVersion,
          expectedVersion
        );
        await syncPartialMutation(res, capturedGen);
        return res;
      }),
  });

  const createElectiveGroup = useMutation({
    mutationFn: ({
      id,
      semesterId,
      payload,
    }: {
      id: number;
      semesterId: number;
      payload: CreateElectiveGroupRequest;
    }) =>
      runCoordinated(id, async (capturedGen) => {
        const res = await academicService.createElectiveGroup(semesterId, payload);
        await syncPartialMutation(res, capturedGen);
        return res;
      }),
  });

  const updateElectiveGroup = useMutation({
    mutationFn: ({
      id,
      semesterId,
      groupId,
      payload,
    }: {
      id: number;
      semesterId: number;
      groupId: number;
      payload: UpdateElectiveGroupRequest;
    }) =>
      runCoordinated(id, async (capturedGen) => {
        const res = await academicService.updateElectiveGroup(semesterId, groupId, payload);
        await syncPartialMutation(res, capturedGen);
        return res;
      }),
  });

  const deleteElectiveGroup = useMutation({
    mutationFn: ({
      id,
      semesterId,
      groupId,
      expectedCurriculumVersion,
      expectedVersion,
    }: {
      id: number;
      semesterId: number;
      groupId: number;
      expectedCurriculumVersion: number;
      expectedVersion: number;
    }) =>
      runCoordinated(id, async (capturedGen) => {
        const res = await academicService.deleteElectiveGroup(
          semesterId,
          groupId,
          expectedCurriculumVersion,
          expectedVersion
        );
        await syncPartialMutation(res, capturedGen);
        return res;
      }),
  });

  const assignSubject = useMutation({
    mutationFn: ({
      id,
      semesterId,
      payload,
    }: {
      id: number;
      semesterId: number;
      payload: CreateCurriculumSubjectRequest;
    }) =>
      runCoordinated(id, async (capturedGen) => {
        const res = await academicService.assignSubject(semesterId, payload);
        await syncPartialMutation(res, capturedGen);
        return res;
      }),
  });

  const createAndAssignSubject = useMutation({
    mutationFn: ({
      id,
      semesterId,
      payload,
    }: {
      id: number;
      semesterId: number;
      payload: InlineCreateCurriculumSubjectRequest;
    }) =>
      runCoordinated(id, async (capturedGen) => {
        const res = await academicService.createAndAssignSubject(semesterId, payload);
        await syncPartialMutation(res, capturedGen);
        if (isSameAuthContext(collegeId, capturedGen)) {
          await queryClient.invalidateQueries({ queryKey: queryKeys.academic.subjectsRoot(collegeId) });
        }
        return res;
      }),
  });

  const updateAssignment = useMutation({
    mutationFn: ({
      id,
      semesterId,
      assignmentId,
      payload,
    }: {
      id: number;
      semesterId: number;
      assignmentId: number;
      payload: UpdateCurriculumSubjectRequest;
    }) =>
      runCoordinated(id, async (capturedGen) => {
        const res = await academicService.updateAssignment(semesterId, assignmentId, payload);
        await syncPartialMutation(res, capturedGen);
        return res;
      }),
  });

  const replaceAssignmentWithNewSubject = useMutation({
    mutationFn: ({
      id,
      semesterId,
      assignmentId,
      payload,
    }: {
      id: number;
      semesterId: number;
      assignmentId: number;
      payload: InlineReplaceCurriculumSubjectRequest;
    }) =>
      runCoordinated(id, async (capturedGen) => {
        const res = await academicService.replaceAssignmentWithNewSubject(
          semesterId,
          assignmentId,
          payload
        );
        await syncPartialMutation(res, capturedGen);
        if (isSameAuthContext(collegeId, capturedGen)) {
          await queryClient.invalidateQueries({ queryKey: queryKeys.academic.subjectsRoot(collegeId) });
        }
        return res;
      }),
  });

  const removeAssignment = useMutation({
    mutationFn: ({
      id,
      semesterId,
      assignmentId,
      expectedCurriculumVersion,
      expectedVersion,
    }: {
      id: number;
      semesterId: number;
      assignmentId: number;
      expectedCurriculumVersion: number;
      expectedVersion: number;
    }) =>
      runCoordinated(id, async (capturedGen) => {
        const res = await academicService.removeAssignment(
          semesterId,
          assignmentId,
          expectedCurriculumVersion,
          expectedVersion
        );
        await syncPartialMutation(res, capturedGen);
        return res;
      }),
  });

  const isMutating = useIsCurriculumMutating(curriculumId);
  const isRefreshStale = useCurriculumRefreshFailed(curriculumId);

  return {
    isMutating,
    isRefreshStale,
    clearRefreshFailed,
    createCurriculum,
    updateDraftCurriculum,
    cloneCurriculum,
    refreshSnapshots,
    publishCurriculum,
    reopenCurriculum,
    archiveCurriculum,
    deleteDraftCurriculum,
    createSemester,
    updateSemester,
    deleteSemester,
    createElectiveGroup,
    updateElectiveGroup,
    deleteElectiveGroup,
    assignSubject,
    createAndAssignSubject,
    updateAssignment,
    replaceAssignmentWithNewSubject,
    removeAssignment,
  };
};

export const useCentralCatalogCourses = (params: CentralCatalogListParams, enabled = true) => {
  const { collegeId, enabled: accessEnabled, authGeneration } = useAcademicAccess();
  return useQuery({
    queryKey: queryKeys.academic.centralCatalog(collegeId, params),
    queryFn: () =>
      runGuardedQuery(collegeId, authGeneration, () =>
        academicService.listCentralCatalogCourses(params)
      ),
    enabled: accessEnabled && enabled,
    retry: (failureCount, error) => {
      if (
        isApiError(error) &&
        (error.status === 401 || error.status === 403 || error.status === 404 || error.status === 409)
      ) {
        return false;
      }
      return failureCount < 2;
    },
  });
};

export const useAdoptionMutations = () => {
  const queryClient = useQueryClient();
  const { collegeId } = useAcademicAccess();

  const refreshAfterAdoption = async (
    detailId: number,
    capturedGen: number,
    committedResult: unknown
  ) => {
    if (!isSameAuthContext(collegeId, capturedGen)) return;
    try {
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: queryKeys.academic.coursesRoot(collegeId) }),
        queryClient.invalidateQueries({ queryKey: queryKeys.academic.summary(collegeId) }),
        queryClient.invalidateQueries({ queryKey: queryKeys.academic.subjectsRoot(collegeId) }),
        queryClient.invalidateQueries({
          queryKey: queryKeys.academic.centralCatalogRoot(collegeId),
        }),
        queryClient.refetchQueries(
          { queryKey: queryKeys.academic.courseDetail(collegeId, detailId), type: 'active' },
          { throwOnError: true }
        ),
      ]);
    } catch (err) {
      throw new AcademicRefreshError(
        'Adoption succeeded, but refreshing the latest academic data failed. Click Refresh to sync.',
        committedResult,
        err
      );
    }
  };

  const adoptCourse = useMutation({
    mutationFn: async (payload: AdoptCourseRequest) => {
      const capturedGen = useAuthStore.getState().authGeneration;
      const detail = await academicService.adoptCourse(payload);
      if (!isSameAuthContext(collegeId, capturedGen)) {
        throw new Error('AUTH_CONTEXT_CHANGED');
      }
      queryClient.setQueryData(queryKeys.academic.courseDetail(collegeId, detail.id), detail);
      await refreshAfterAdoption(detail.id, capturedGen, detail);
      return detail;
    },
  });

  const adoptTemplate = useMutation({
    mutationFn: async ({
      courseId,
      payload,
    }: {
      courseId: number;
      payload: AdoptTemplateRequest;
    }) => {
      const capturedGen = useAuthStore.getState().authGeneration;
      const created = await academicService.adoptTemplate(courseId, payload);
      if (!isSameAuthContext(collegeId, capturedGen)) {
        throw new Error('AUTH_CONTEXT_CHANGED');
      }
      await refreshAfterAdoption(courseId, capturedGen, created);
      return created;
    },
  });

  return { adoptCourse, adoptTemplate };
};

export const useCentralCurriculumPreview = (curriculumId: number | null, enabled = true) => {
  const { collegeId, enabled: accessEnabled, authGeneration } = useAcademicAccess();
  return useQuery({
    queryKey: queryKeys.academic.centralCurriculumPreview(collegeId, curriculumId ?? 0),
    queryFn: () =>
      runGuardedQuery(collegeId, authGeneration, () =>
        academicService.previewCentralCurriculum(curriculumId as number)
      ),
    enabled: accessEnabled && enabled && Boolean(curriculumId && curriculumId > 0),
    retry: (failureCount, error) => {
      if (
        isApiError(error) &&
        (error.status === 401 || error.status === 403 || error.status === 404 || error.status === 409)
      ) {
        return false;
      }
      return failureCount < 2;
    },
  });
};

export const useCollegeCurriculumDeviations = (curriculumId: number | null, enabled = true) => {
  const { collegeId, enabled: accessEnabled, authGeneration } = useAcademicAccess();
  return useQuery({
    queryKey: queryKeys.academic.curriculumDeviations(collegeId, curriculumId ?? 0),
    queryFn: () =>
      runGuardedQuery(collegeId, authGeneration, () =>
        academicService.listActiveCurriculumDeviations(curriculumId as number)
      ),
    enabled: accessEnabled && enabled && Boolean(curriculumId && curriculumId > 0),
  });
};
