export type CourseBatchStatus = 'ACTIVE' | 'CLOSED';
export type BatchSectionStatus = 'ACTIVE' | 'INACTIVE';
export type MentorStatus = 'ACTIVE' | 'INACTIVE';
export type MentorAllocationStatus = 'ACTIVE' | 'INACTIVE';

export interface CourseBatchSummaryResponse {
  totalBatches: number;
  activeBatches: number;
  totalCoursesWithBatches: number;
  totalStudents: number;
}

export interface CourseBatchResponse {
  id: number;
  collegeId: number;
  courseId: number;
  courseCode: string;
  courseName: string;
  durationSemesters: number;
  curriculumId: number;
  curriculumVersionNumber: number;
  curriculumVersionLabel: string;
  academicYearId: number;
  academicYearCode: string;
  academicYearName: string;
  code: string;
  name: string;
  intakeCapacity: number;
  sectionRequired: boolean;
  activeSectionCount: number;
  totalActiveSectionCapacity: number;
  currentStrength: number;
  hasOperationalReferences: boolean;
  status: CourseBatchStatus;
  closedAt: string | null;
  version: number;
  createdAt: string;
  updatedAt: string;
}

export interface CourseBatchListParams {
  search?: string;
  courseId?: number | '';
  academicYearId?: number | '';
  status?: CourseBatchStatus | '';
  page?: number;
  size?: number;
}

export interface CreateCourseBatchRequest {
  courseId: number;
  curriculumId: number;
  academicYearId: number;
  code: string;
  name: string;
  intakeCapacity: number;
  sectionRequired: boolean;
}

export interface UpdateCourseBatchRequest {
  code: string;
  name: string;
  intakeCapacity: number;
  sectionRequired: boolean;
  expectedVersion: number;
}

export interface SectionMentorAllocationResponse {
  id: number;
  collegeId: number;
  sectionId: number;
  mentorId: number;
  mentorStaffCode: string;
  mentorFullName: string;
  mentorDepartment: string | null;
  rollStart: number;
  rollEnd: number;
  status: MentorAllocationStatus;
  effectiveFrom: string;
  effectiveTo: string | null;
  version: number;
}

export interface BatchSectionResponse {
  id: number;
  collegeId: number;
  batchId: number;
  batchCode: string;
  batchName: string;
  courseId: number | null;
  courseCode: string;
  courseName: string;
  code: string;
  name: string;
  capacity: number;
  currentStrength: number;
  hasOperationalReferences: boolean;
  status: BatchSectionStatus;
  activeMentorAllocations: SectionMentorAllocationResponse[];
  version: number;
  createdAt: string;
  updatedAt: string;
}

export interface BatchSectionListParams {
  batchId?: number | '';
  search?: string;
  status?: BatchSectionStatus | '';
  page?: number;
  size?: number;
}

export interface CreateBatchSectionRequest {
  code: string;
  name: string;
  capacity: number;
}

export interface UpdateBatchSectionRequest {
  code: string;
  name: string;
  capacity: number;
  status: BatchSectionStatus;
  expectedVersion: number;
}

export interface MentorResponse {
  id: number;
  collegeId: number;
  staffCode: string;
  fullName: string;
  email: string | null;
  phone: string | null;
  department: string | null;
  linkedUserId: number | null;
  status: MentorStatus;
  version: number;
  createdAt: string;
  updatedAt: string;
}

export interface MentorListParams {
  search?: string;
  status?: MentorStatus | '';
  page?: number;
  size?: number;
}

export interface CreateMentorRequest {
  staffCode: string;
  fullName: string;
  email?: string | null;
  phone?: string | null;
  department?: string | null;
}

export interface UpdateMentorRequest {
  staffCode: string;
  fullName: string;
  email?: string | null;
  phone?: string | null;
  department?: string | null;
  status: MentorStatus;
  expectedVersion: number;
}

export interface AllocateSectionMentorRequest {
  mentorId: number;
  rollStart: number;
  rollEnd: number;
}
