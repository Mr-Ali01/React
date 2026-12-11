export type AcademicYearStatus = 'ACTIVE' | 'CLOSED';

export interface AcademicYearResponse {
  id: number;
  collegeId: number;
  code: string;
  name: string;
  startDate: string;
  endDate: string;
  current: boolean;
  status: AcademicYearStatus;
  hasOperationalReferences: boolean;
  closedAt: string | null;
  version: number;
  createdAt: string;
  updatedAt: string;
}

export interface AcademicYearSummaryResponse {
  totalCount: number;
  activeCount: number;
  closedCount: number;
  currentAcademicYearId: number | null;
  currentAcademicYearCode: string | null;
  currentAcademicYearName: string | null;
}

export interface AcademicYearListParams {
  search?: string;
  status?: AcademicYearStatus | '';
  page?: number;
  size?: number;
}

export interface CreateAcademicYearRequest {
  code: string;
  name: string;
  startDate: string;
  endDate: string;
  setAsCurrent: boolean;
}

export interface UpdateAcademicYearRequest {
  code: string;
  name: string;
  startDate: string;
  endDate: string;
  expectedVersion: number;
}

export interface AcademicYearVersionRequest {
  expectedVersion: number;
}
