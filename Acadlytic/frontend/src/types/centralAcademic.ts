import type {
  AcademicRecordStatus,
  AcademicUnitType,
  CourseDegreeType,
  CurriculumRequirementType,
  CurriculumStatus,
} from './academic';

export type UniversityType =
  | 'STATE'
  | 'CENTRAL'
  | 'DEEMED'
  | 'PRIVATE'
  | 'AUTONOMOUS'
  | 'OTHER';

export type CentralCourseOfferingScope =
  | 'AFFILIATED_COLLEGE'
  | 'CAMPUS_ONLY'
  | 'AUTONOMOUS'
  | 'ALL';

export type CentralTemplateVerificationStatus =
  | 'UNVERIFIED'
  | 'PLATFORM_DEFAULT'
  | 'VERIFIED_OFFICIAL';

export type DeviationTargetField = 'CREDITS' | 'MAX_MARKS' | 'PASSING_MARKS';

export type DeviationAuthorizationStatus = 'ACTIVE' | 'CONSUMED' | 'REVOKED';

export interface UniversityResponse {
  id: number;
  code: string;
  name: string;
  shortName: string | null;
  location: string | null;
  universityType: UniversityType;
  status: AcademicRecordStatus;
  version: number;
  createdAt: string;
  updatedAt: string;
}

export interface UniversityListParams {
  search?: string;
  status?: AcademicRecordStatus;
  page?: number;
  size?: number;
}

export interface CreateUniversityRequest {
  code: string;
  name: string;
  shortName?: string | null;
  location?: string | null;
  universityType: UniversityType;
}

export interface UpdateUniversityRequest {
  name: string;
  shortName?: string | null;
  location?: string | null;
  universityType: UniversityType;
  expectedVersion: number;
}

export interface ReconcileCollegeUniversityRequest {
  universityId: number;
  reason: string;
  expectedVersion: number;
}

export interface ReconcileCollegeUniversityResponse {
  collegeId: number;
  universityId: number;
  universityCode: string;
  universityName: string;
  version: number;
}

export interface CentralCourseResponse {
  id: number;
  universityId: number | null;
  code: string;
  name: string;
  degreeType: CourseDegreeType;
  courseFamily: string;
  variantName: string | null;
  offeringScope: CentralCourseOfferingScope;
  durationSemesters: number;
  status: AcademicRecordStatus;
  curriculumReady: boolean;
  adopted: boolean;
  version: number;
  universityMapped?: boolean;
  mappedUniversityName?: string | null;
}

export interface CentralCourseListParams {
  universityId?: number;
  status?: AcademicRecordStatus;
  degreeType?: CourseDegreeType;
  courseFamily?: string;
  search?: string;
  page?: number;
  size?: number;
}

export interface CreateCentralCourseRequest {
  universityId?: number | null;
  code: string;
  name: string;
  degreeType: CourseDegreeType;
  courseFamily: string;
  variantName?: string | null;
  offeringScope: CentralCourseOfferingScope;
  durationSemesters: number;
}

export interface UpdateCentralCourseRequest {
  name: string;
  variantName?: string | null;
  offeringScope: CentralCourseOfferingScope;
  durationSemesters: number;
  expectedVersion: number;
}

export interface CentralSubjectResponse {
  id: number;
  universityId: number | null;
  officialCode: string;
  officialName: string;
  contextKey: string;
  defaultUnitType: AcademicUnitType;
  status: AcademicRecordStatus;
  version: number;
}

export interface CentralSubjectListParams {
  universityId?: number;
  status?: AcademicRecordStatus;
  unitType?: AcademicUnitType;
  search?: string;
  page?: number;
  size?: number;
}

export interface CreateCentralSubjectRequest {
  universityId?: number | null;
  officialCode: string;
  officialName: string;
  contextKey: string;
  defaultUnitType: AcademicUnitType;
}

export interface UpdateCentralSubjectRequest {
  officialName: string;
  defaultUnitType: AcademicUnitType;
  expectedVersion: number;
}

export interface CentralCurriculumSummaryResponse {
  id: number;
  universityId: number | null;
  centralCourseId: number;
  versionNumber: number;
  versionLabel: string;
  schemeLabel: string;
  academicYearRef: string | null;
  durationSemesters: number;
  syllabusSourceTitle: string | null;
  syllabusSourceUrl: string | null;
  verificationStatus: CentralTemplateVerificationStatus;
  status: CurriculumStatus;
  version: number;
}

export interface CentralElectiveGroupResponse {
  id: number;
  code: string;
  name: string;
  minSelectCount: number;
  maxSelectCount: number;
  requiredCredits: number;
}

export interface CentralCurriculumSubjectResponse {
  id: number;
  centralSubjectId: number;
  officialAssignmentCode: string | null;
  officialSubjectCode: string;
  officialSubjectName: string;
  effectiveCode: string;
  unitType: AcademicUnitType;
  requirementType: CurriculumRequirementType;
  isMandatoryOfficial: boolean;
  credits: number;
  maxMarks: number | null;
  passingMarks: number | null;
  displayOrder: number;
}

export interface CentralSemesterDetailResponse {
  id: number;
  semesterNumber: number;
  name: string;
  electiveGroups: CentralElectiveGroupResponse[];
  subjects: CentralCurriculumSubjectResponse[];
}

export interface CentralCurriculumReadinessIssue {
  code: string;
  semesterNumber: number | null;
  electiveGroupCode: string | null;
  message: string;
}

export interface CentralCurriculumReadinessResponse {
  ready: boolean;
  issues: CentralCurriculumReadinessIssue[];
}

export interface CentralCurriculumDetailResponse {
  id: number;
  universityId: number | null;
  centralCourseId: number;
  versionNumber: number;
  versionLabel: string;
  schemeLabel: string;
  academicYearRef: string | null;
  durationSemesters: number;
  syllabusSourceTitle: string | null;
  syllabusSourceUrl: string | null;
  verificationStatus: CentralTemplateVerificationStatus;
  status: CurriculumStatus;
  version: number;
  semesters: CentralSemesterDetailResponse[];
  clonedFromCentralCurriculumId?: number | null;
  readiness?: CentralCurriculumReadinessResponse | null;
}

export interface CreateCentralCurriculumRequest {
  versionLabel: string;
  schemeLabel: string;
  academicYearRef?: string | null;
  durationSemesters: number;
  syllabusSourceTitle?: string | null;
  syllabusSourceUrl?: string | null;
  universityId?: number | null;
  platformDefault?: boolean | null;
}

export interface UpdateCentralCurriculumRequest {
  versionLabel: string;
  schemeLabel: string;
  academicYearRef?: string | null;
  durationSemesters: number;
  syllabusSourceTitle?: string | null;
  syllabusSourceUrl?: string | null;
  universityId?: number | null;
  expectedCurriculumVersion: number;
}

export interface CloneCentralCurriculumRequest {
  versionLabel: string;
  universityId?: number | null;
  platformDefault?: boolean | null;
}

export interface UpdateCentralSemesterRequest {
  name: string;
  expectedCurriculumVersion: number;
}

export interface UpdateCentralElectiveGroupRequest {
  code: string;
  name: string;
  minSelectCount: number;
  maxSelectCount: number;
  requiredCredits: number;
  expectedCurriculumVersion: number;
}

export interface UpdateCentralCurriculumSubjectRequest {
  officialAssignmentCode?: string | null;
  unitType: AcademicUnitType;
  requirementType: CurriculumRequirementType;
  centralElectiveGroupId?: number | null;
  isMandatoryOfficial: boolean;
  credits: number;
  maxMarks?: number | null;
  passingMarks?: number | null;
  displayOrder: number;
  expectedCurriculumVersion: number;
}

export interface UniversityCentralCourseResponse {
  id: number;
  universityId: number;
  centralCourseId: number;
  courseCode: string | null;
  courseName: string | null;
  degreeType: CourseDegreeType | null;
  courseFamily: string | null;
  variantName: string | null;
  durationSemesters: number | null;
  sourceCourseCode: string | null;
  status: AcademicRecordStatus;
  defaultCentralCurriculumId: number | null;
  version: number;
}

export interface AssociateUniversityCourseRequest {
  centralCourseId: number;
  sourceCourseCode?: string | null;
  defaultCentralCurriculumId?: number | null;
}

export interface UpdateUniversityCourseAssociationRequest {
  status: AcademicRecordStatus;
  sourceCourseCode?: string | null;
  defaultCentralCurriculumId?: number | null;
  expectedVersion: number;
}

export interface CreateCentralSemesterRequest {
  semesterNumber: number;
  name: string;
  expectedCurriculumVersion: number;
}

export interface CreateCentralElectiveGroupRequest {
  code: string;
  name: string;
  minSelectCount: number;
  maxSelectCount: number;
  requiredCredits: number;
  expectedCurriculumVersion: number;
}

export interface CreateCentralCurriculumSubjectRequest {
  centralSubjectId: number;
  officialAssignmentCode?: string | null;
  unitType: AcademicUnitType;
  requirementType: CurriculumRequirementType;
  centralElectiveGroupId?: number | null;
  isMandatoryOfficial: boolean;
  credits: number;
  maxMarks?: number | null;
  passingMarks?: number | null;
  displayOrder: number;
  expectedCurriculumVersion: number;
}

export interface AuthorizeDeviationRequest {
  curriculumSubjectId: number;
  targetField: DeviationTargetField;
  authorizedValue: string;
  reason: string;
  provenanceRef: string;
}

export interface DeviationAuthorizationResponse {
  id: number;
  collegeId: number;
  curriculumId: number;
  curriculumSubjectId: number | null;
  targetField: DeviationTargetField;
  authorizedValue: string;
  reason: string;
  provenanceRef: string;
  authorizedByUserId: number;
  authorizedAt: string;
  consumedAt: string | null;
  status: DeviationAuthorizationStatus;
}

export interface SuperAdminDeviationCurriculumResponse {
  curriculumId: number;
  courseId: number;
  courseCode: string;
  courseName: string;
  versionNumber: number;
  versionLabel: string;
  status: CurriculumStatus;
  version: number;
  sourceCentralCurriculumId: number | null;
  sourceSchemeLabel: string | null;
}

export interface SuperAdminDeviationSubjectResponse {
  curriculumSubjectId: number;
  semesterId: number;
  semesterNumber: number | null;
  semesterName: string | null;
  assignmentCode: string | null;
  effectiveCode: string;
  officialSubjectCode: string | null;
  officialSubjectName: string | null;
  localSubjectName: string;
  unitType: AcademicUnitType;
  requirementType: CurriculumRequirementType;
  officialCredits: number | null;
  credits: number;
  officialMaxMarks: number | null;
  maxMarks: number | null;
  officialPassingMarks: number | null;
  passingMarks: number | null;
  isMandatoryOfficial: boolean;
}

export type CentralSubjectRequestStatus = 'PENDING' | 'APPROVED' | 'MATCHED' | 'REJECTED';

export interface CentralSubjectRequestResponse {
  id: number;
  originatingCollegeId: number;
  originatingCollegeCode: string | null;
  originatingCollegeName: string | null;
  originatingSubjectId: number | null;
  requestedByUserId: number | null;
  requestedCode: string;
  requestedName: string;
  contextKey: string;
  unitType: AcademicUnitType;
  status: CentralSubjectRequestStatus;
  requestCount: number;
  lastRequestedByCollegeId: number | null;
  lastRequestedAt: string;
  resolvedCentralSubjectId: number | null;
  resolvedCentralSubjectCode: string | null;
  resolvedCentralSubjectName: string | null;
  reviewedByUserId: number | null;
  reviewedByEmail: string | null;
  reviewedAt: string | null;
  decisionNote: string | null;
  rejectionReason: string | null;
  version: number;
  createdAt: string;
  updatedAt: string;
}

export interface CentralSubjectRequestListParams {
  status?: CentralSubjectRequestStatus | '';
  unitType?: AcademicUnitType | '';
  search?: string;
  page?: number;
  size?: number;
}

export interface ApproveCentralSubjectRequest {
  officialCode?: string | null;
  officialName?: string | null;
  contextKey?: string | null;
  defaultUnitType?: AcademicUnitType | null;
  decisionNote?: string | null;
  expectedVersion: number;
}

export interface MatchCentralSubjectRequest {
  centralSubjectId: number;
  decisionNote?: string | null;
  expectedVersion: number;
}

export interface RejectCentralSubjectRequest {
  rejectionReason: string;
  expectedVersion: number;
}
