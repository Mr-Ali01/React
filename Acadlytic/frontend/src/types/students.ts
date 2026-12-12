export type StudentStatus = 'DRAFT' | 'ACTIVE' | 'INACTIVE';
export type StudentGender = 'MALE' | 'FEMALE' | 'OTHER' | 'PREFER_NOT_TO_SAY';
export type StudentLifecycleStatus =
  | 'DRAFT'
  | 'ADMITTED'
  | 'ACTIVE'
  | 'ON_HOLD'
  | 'DISCONTINUED'
  | 'TRANSFERRED'
  | 'COMPLETED';

export interface StudentDirectorySummaryResponse {
  totalStudents: number;
  activeStudents: number;
  draftStudents: number;
  inactiveStudents: number;
  activeEnrollments: number;
}

export interface StudentDirectoryItemResponse {
  id: number;
  studentCode: string | null;
  hallTicketNumber: string | null;
  fullName: string;
  email: string | null;
  phone: string | null;
  status: StudentStatus;
  primaryEnrollmentId: number | null;
  courseCode: string | null;
  courseName: string | null;
  batchCode: string | null;
  sectionCode: string | null;
  academicYearCode: string | null;
  currentSemesterNumber: number | null;
  lifecycleStatus: StudentLifecycleStatus | null;
}

export interface StudentDirectoryListParams {
  search?: string;
  courseId?: number | '';
  batchId?: number | '';
  sectionId?: number | '';
  status?: StudentStatus | '';
  lifecycleStatus?: StudentLifecycleStatus | '';
  page?: number;
  size?: number;
}

export interface StudentEnrollmentSummaryResponse {
  id: number;
  collegeId: number;
  studentId: number;
  courseId: number;
  courseCode: string;
  courseName: string;
  curriculumId: number;
  curriculumVersionNumber: number;
  curriculumVersionLabel: string;
  academicYearId: number;
  academicYearCode: string;
  academicYearName: string;
  batchId: number;
  batchCode: string;
  batchName: string;
  sectionId: number | null;
  sectionCode: string | null;
  sectionName: string | null;
  hallTicketNumber: string | null;
  sectionRollNumber: number | null;
  admissionDate: string | null;
  startingSemesterNumber: number;
  currentSemesterNumber: number;
  lifecycleStatus: StudentLifecycleStatus;
  version: number;
  createdAt: string;
  updatedAt: string;
}

export interface StudentDocumentResponse {
  id: number;
  studentId: number;
  documentType: string;
  originalFilename: string;
  mimeType: string;
  fileSizeBytes: number;
  sha256Checksum: string;
  createdAt: string;
}

export interface StudentLifecycleEventResponse {
  id: number;
  enrollmentId: number | null;
  eventType: string;
  fromValue: string | null;
  toValue: string | null;
  reason: string | null;
  actorUserId: number | null;
  createdAt: string;
}

export interface StudentProfileResponse {
  id: number;
  collegeId: number;
  studentCode: string | null;
  fullName: string;
  dateOfBirth: string | null;
  gender: StudentGender | null;
  email: string | null;
  phone: string | null;
  guardianName: string | null;
  guardianPhone: string | null;
  addressLine: string | null;
  universityRegistrationNumber: string | null;
  status: StudentStatus;
  version: number;
  createdAt: string;
  updatedAt: string;
  enrollments: StudentEnrollmentSummaryResponse[];
  documents: StudentDocumentResponse[];
  lifecycleEvents: StudentLifecycleEventResponse[];
}

export interface UpdateStudentProfileRequest {
  fullName: string;
  dateOfBirth?: string | null;
  gender?: StudentGender | null;
  email?: string | null;
  phone?: string | null;
  guardianName?: string | null;
  guardianPhone?: string | null;
  addressLine?: string | null;
  universityRegistrationNumber?: string | null;
  expectedVersion: number;
}

export interface CorrectHallTicketRequest {
  hallTicketNumber: string;
  reason: string;
  expectedVersion: number;
}

export type RegistrationMode = 'SAVE_DRAFT' | 'REGISTER' | 'REGISTER_AND_ENROLL';
export type SemesterEnrollmentStatus = 'ACTIVE' | 'PROMOTED' | 'COMPLETED' | 'WITHDRAWN';
export type ElectiveSelectionStatus = 'NOT_REQUIRED' | 'PENDING_SELECTION' | 'COMPLETED';
export type SubjectAllocationSource = 'AUTO_MANDATORY' | 'ELECTIVE_SELECTION' | 'MANUAL_ADJUSTMENT';
export type SubjectAllocationStatus = 'ALLOCATED' | 'DROPPED';

export interface StudentSubjectAllocationResponse {
  id: number;
  curriculumSubjectId: number;
  subjectCode: string;
  subjectName: string;
  unitType: 'THEORY' | 'LAB' | 'PROJECT' | 'SEMINAR' | 'PRACTICAL';
  requirementType: 'CORE' | 'ELECTIVE' | 'NON_CREDIT';
  credits: number;
  maxMarks: number | null;
  passingMarks: number | null;
  allocationSource: SubjectAllocationSource;
  status: SubjectAllocationStatus;
  createdAt: string;
}

export interface StudentSemesterEnrollmentResponse {
  id: number;
  enrollmentId: number;
  curriculumId: number;
  semesterId: number;
  academicYearId: number;
  academicYearCode: string | null;
  semesterNumber: number;
  sectionId: number | null;
  sectionCodeSnapshot: string | null;
  sectionNameSnapshot: string | null;
  sectionRollNumber: number | null;
  status: SemesterEnrollmentStatus;
  electiveSelectionStatus: ElectiveSelectionStatus;
  promotedAt: string | null;
  version: number;
  createdAt: string;
  subjectAllocations: StudentSubjectAllocationResponse[];
}

export interface StudentRegistrationRequest {
  mode: RegistrationMode;
  existingStudentId?: number | null;
  draftEnrollmentId?: number | null;
  expectedStudentVersion?: number | null;
  expectedEnrollmentVersion?: number | null;
  fullName: string;
  dateOfBirth?: string | null;
  gender?: StudentGender | null;
  email?: string | null;
  phone?: string | null;
  guardianName?: string | null;
  guardianPhone?: string | null;
  addressLine?: string | null;
  universityRegistrationNumber?: string | null;
  courseId: number;
  batchId: number;
  sectionId?: number | null;
  hallTicketNumber?: string | null;
  sectionRollNumber?: number | null;
  admissionDate?: string | null;
  startingSemesterNumber?: number | null;
  selectedElectiveCurriculumSubjectIds?: number[] | null;
}

export interface StudentRegistrationResponse {
  student: StudentProfileResponse;
  enrollment: StudentEnrollmentSummaryResponse;
  semesterEnrollment?: StudentSemesterEnrollmentResponse | null;
}

export interface PreviewSubjectItem {
  curriculumSubjectId: number;
  effectiveCode: string;
  effectiveName: string;
  unitType: 'THEORY' | 'LAB' | 'PROJECT' | 'SEMINAR' | 'PRACTICAL';
  requirementType: 'CORE' | 'ELECTIVE' | 'NON_CREDIT';
  credits: number;
  maxMarks: number | null;
  passingMarks: number | null;
  electiveGroupId: number | null;
}

export interface PreviewElectiveGroup {
  electiveGroupId: number;
  code: string;
  name: string;
  minSelectCount: number;
  maxSelectCount: number;
  requiredCredits: number;
  options: PreviewSubjectItem[];
}

export interface SemesterAllocationPreviewResponse {
  batchId: number;
  batchCode: string;
  curriculumId: number;
  curriculumVersionNumber: number;
  curriculumVersionLabel: string;
  semesterId: number;
  semesterNumber: number;
  semesterName: string;
  mandatorySubjects: PreviewSubjectItem[];
  electiveGroups: PreviewElectiveGroup[];
}

export interface AllocateSemesterSubjectsRequest {
  selectedElectiveCurriculumSubjectIds: number[];
  expectedSemesterEnrollmentVersion?: number | null;
}

export type ImportFileFormat = 'XLSX' | 'CSV';
export type ImportJobStatus =
  | 'PREVIEWED'
  | 'EXECUTING'
  | 'COMPLETED'
  | 'COMPLETED_WITH_ERRORS'
  | 'FAILED'
  | 'EXPIRED';
export type ImportRowValidationStatus = 'VALID' | 'INVALID';
export type ImportRowExecutionStatus = 'PENDING' | 'SUCCEEDED' | 'FAILED' | 'SKIPPED';

export interface BulkImportColumnDefinition {
  key: string;
  label: string;
  required: boolean;
  description: string;
  sampleValue: string;
}

export interface StudentImportRowPreviewResponse {
  id: number;
  importRowNumber: number;
  hallTicketNumber: string | null;
  fullName: string;
  courseCode: string;
  batchCode: string;
  sectionCode: string;
  validationStatus: ImportRowValidationStatus;
  executionStatus: ImportRowExecutionStatus;
  duplicateInFile: boolean;
  duplicateInDatabase: boolean;
  errorCode: string | null;
  errorMessage: string | null;
  createdStudentId: number | null;
  createdEnrollmentId: number | null;
  executedAt: string | null;
}

export interface StudentImportJobResponse {
  id: number;
  sourceFilename: string;
  fileFormat: ImportFileFormat;
  status: ImportJobStatus;
  totalRows: number;
  validRows: number;
  invalidRows: number;
  duplicateRows: number;
  succeededRows: number;
  failedRows: number;
  skippedRows: number;
  pendingRows: number;
  startedAt: string | null;
  completedAt: string | null;
  expiresAt: string;
  version: number;
  createdAt: string;
  rows: StudentImportRowPreviewResponse[];
}

export interface StudentImportTemplateMetadataResponse {
  columns: BulkImportColumnDefinition[];
  courses: Array<{ id: number; code: string; name: string; durationSemesters: number }>;
  batches: Array<{
    id: number;
    code: string;
    name: string;
    courseCode: string;
    academicYearCode: string;
    sectionRequired: boolean;
  }>;
  sections: Array<{ id: number; code: string; name: string; batchCode: string; capacity: number }>;
}

export interface ConfirmStudentImportRequest {
  mode: RegistrationMode;
  expectedVersion?: number | null;
}

export interface PromoteSemesterRequest {
  targetAcademicYearId: number;
  expectedCurrentSemester: number;
  expectedEnrollmentVersion: number;
  selectedElectiveCurriculumSubjectIds?: number[] | null;
  remarks?: string | null;
}

export interface PromoteSemesterResponse {
  enrollment: StudentEnrollmentSummaryResponse;
  previousSemester: StudentSemesterEnrollmentResponse;
  newSemester: StudentSemesterEnrollmentResponse;
}

export interface BulkPromotionCandidateResponse {
  enrollmentId: number;
  studentId: number;
  studentCode: string | null;
  hallTicketNumber: string | null;
  fullName: string;
  sectionCode: string | null;
  currentSemesterNumber: number;
  targetSemesterNumber: number | null;
  lifecycleStatus: StudentLifecycleStatus;
  enrollmentVersion: number;
  eligible: boolean;
  ineligibilityCode: string | null;
  ineligibilityReason: string | null;
}

export interface BulkPromotionPreviewResponse {
  courseId: number;
  courseCode: string;
  batchId: number;
  batchCode: string;
  fromSemesterNumber: number;
  toSemesterNumber: number | null;
  targetAcademicYearId: number;
  targetAcademicYearCode: string;
  totalEvaluated: number;
  eligibleCount: number;
  ineligibleCount: number;
  candidates: BulkPromotionCandidateResponse[];
}

export interface BulkPromotionExecuteRequest {
  courseId: number;
  batchId: number;
  fromSemesterNumber: number;
  targetAcademicYearId: number;
  items: Array<{ enrollmentId: number; expectedEnrollmentVersion: number }>;
  selectedElectiveCurriculumSubjectIds?: number[] | null;
  remarks?: string | null;
}

export interface BulkPromotionExecuteResponse {
  totalRequested: number;
  succeededCount: number;
  skippedCount: number;
  failedCount: number;
  results: Array<{
    enrollmentId: number;
    studentCode: string | null;
    fullName: string;
    outcome: 'SUCCEEDED' | 'SKIPPED' | 'FAILED';
    errorCode: string | null;
    errorMessage: string | null;
    newSemesterNumber: number | null;
  }>;
}

export interface TransitionLifecycleRequest {
  targetStatus: StudentLifecycleStatus;
  reason?: string | null;
  effectiveDate?: string | null;
  selectedElectiveCurriculumSubjectIds?: number[] | null;
  expectedEnrollmentVersion: number;
}

export interface TransferSectionRequest {
  targetSectionId: number | null;
  newSectionRollNumber?: number | null;
  reason: string;
  expectedEnrollmentVersion: number;
}

export interface LifecycleSummaryResponse {
  admittedCount: number;
  activeCount: number;
  onHoldCount: number;
  discontinuedCount: number;
  transferredCount: number;
  completedCount: number;
}

export interface LifecycleRecordItemResponse {
  enrollmentId: number;
  studentId: number;
  studentCode: string | null;
  hallTicketNumber: string | null;
  fullName: string;
  courseId: number;
  courseCode: string;
  courseName: string;
  batchId: number;
  batchCode: string;
  sectionId: number | null;
  sectionCode: string | null;
  sectionRollNumber: number | null;
  currentSemesterNumber: number;
  durationSemesters: number;
  lifecycleStatus: StudentLifecycleStatus;
  enrollmentVersion: number;
  updatedAt: string;
  allowedTransitions: StudentLifecycleStatus[];
}

export interface LifecycleRecordsListParams {
  search?: string;
  courseId?: number | '';
  batchId?: number | '';
  sectionId?: number | '';
  lifecycleStatus?: StudentLifecycleStatus | '';
  page?: number;
  size?: number;
}
