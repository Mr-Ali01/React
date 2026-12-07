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

export type CentralTemplateVerificationStatus = 'UNVERIFIED' | 'VERIFIED_OFFICIAL';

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
  universityId: number;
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
  universityId: number;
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
  universityId: number;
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
  search?: string;
  page?: number;
  size?: number;
}

export interface CreateCentralSubjectRequest {
  universityId: number;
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
  universityId: number;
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

export interface CentralCurriculumDetailResponse {
  id: number;
  universityId: number;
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
}

export interface CreateCentralCurriculumRequest {
  versionLabel: string;
  schemeLabel: string;
  academicYearRef?: string | null;
  durationSemesters: number;
  syllabusSourceTitle?: string | null;
  syllabusSourceUrl?: string | null;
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
