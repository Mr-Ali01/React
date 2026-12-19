import { apiClient } from './api';
import type {
  SemesterResultDirectoryPage,
  StudentAttemptHistoryView,
  StudentResultDetailView,
  StudentResultDirectoryPage,
} from '@/types/resultRecords';

const BASE = '/college/results/records';

function unwrap<T>(payload: T | { data: T }): T {
  if (
    payload !== null &&
    typeof payload === 'object' &&
    'data' in payload &&
    'success' in payload
  ) {
    return (payload as { data: T }).data;
  }
  return payload as T;
}

export const resultRecordsService = {
  async listStudents(params: {
    courseId?: number;
    batchId?: number;
    semesterId?: number;
    search?: string;
    page?: number;
    size?: number;
  }): Promise<StudentResultDirectoryPage> {
    const res = await apiClient.get<StudentResultDirectoryPage>(
      `${BASE}/students`,
      { params }
    );
    return unwrap(res.data);
  },

  async getStudentDetail(
    enrollmentId: number,
    semesterId?: number
  ): Promise<StudentResultDetailView> {
    const res = await apiClient.get<StudentResultDetailView>(
      `${BASE}/students/${enrollmentId}`,
      { params: semesterId ? { semesterId } : undefined }
    );
    return unwrap(res.data);
  },

  async listSemesters(params: {
    academicYearId?: number;
    courseId?: number;
    batchId?: number;
    semesterId?: number;
    examContextId?: number;
    publicationReleaseId?: number;
    search?: string;
    page?: number;
    size?: number;
  }): Promise<SemesterResultDirectoryPage> {
    const res = await apiClient.get<SemesterResultDirectoryPage>(
      `${BASE}/semesters`,
      { params }
    );
    return unwrap(res.data);
  },

  async getAttemptHistory(
    enrollmentId: number,
    semesterId?: number
  ): Promise<StudentAttemptHistoryView> {
    const res = await apiClient.get<StudentAttemptHistoryView>(
      `${BASE}/students/${enrollmentId}/attempts`,
      { params: semesterId ? { semesterId } : undefined }
    );
    return unwrap(res.data);
  },
};
