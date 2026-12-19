import { useQuery } from '@tanstack/react-query';
import { queryKeys } from '@/services/queryKeys';
import { resultRecordsService } from '@/services/resultRecordsService';
import { useAuthStore } from '@/stores/authStore';

function useCollegeId() {
  return useAuthStore((s) => s.user?.collegeId);
}

export function useStudentResultDirectory(params: {
  courseId?: number;
  batchId?: number;
  semesterId?: number;
  search?: string;
  page?: number;
  size?: number;
}) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.recordsStudents(
      collegeId,
      params as Record<string, unknown>
    ),
    queryFn: () => resultRecordsService.listStudents(params),
  });
}

export function useStudentResultDetail(enrollmentId: number, semesterId?: number) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.recordsStudentDetail(
      collegeId,
      enrollmentId,
      semesterId
    ),
    queryFn: () => resultRecordsService.getStudentDetail(enrollmentId, semesterId),
    enabled: enrollmentId > 0,
  });
}

export function useSemesterResultDirectory(params: {
  academicYearId?: number;
  courseId?: number;
  batchId?: number;
  semesterId?: number;
  examContextId?: number;
  publicationReleaseId?: number;
  search?: string;
  page?: number;
  size?: number;
}) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.recordsSemesters(
      collegeId,
      params as Record<string, unknown>
    ),
    queryFn: () => resultRecordsService.listSemesters(params),
  });
}

export function useStudentAttemptHistory(enrollmentId: number, semesterId?: number) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.recordsAttemptHistory(
      collegeId,
      enrollmentId,
      semesterId
    ),
    queryFn: () => resultRecordsService.getAttemptHistory(enrollmentId, semesterId),
    enabled: enrollmentId > 0,
  });
}
