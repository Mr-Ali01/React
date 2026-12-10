import type { PageResponse } from './index';
import type {
  CentralCourseResponse,
  CentralCurriculumSummaryResponse,
} from './centralAcademic';

export type CourseDegreeType = 'UG' | 'PG' | 'DIPLOMA' | 'CERTIFICATE';
export type AcademicRecordStatus = 'ACTIVE' | 'INACTIVE';
export type CurriculumStatus = 'DRAFT' | 'PUBLISHED' | 'ARCHIVED';
export type AcademicUnitType = 'THEORY' | 'PRACTICAL' | 'LAB' | 'PROJECT' | 'SEMINAR';
export type CurriculumRequirementType = 'CORE' | 'ELECTIVE' | 'NON_CREDIT';

export interface AcademicSummaryResponse {
  activeCoursesCount: number;
  draftCurriculaCount: number;
  publishedCurriculaCount: number;
  activeSubjectsCount: number;
  universityReconciled?: boolean;
  manualSubjectCreationAllowed?: boolean;
  manualSubjectCreationBlockedReason?: string | null;
}

export interface CurriculumSummaryResponse {
  id: number;
  courseId: number;
  versionNumber: number;
  versionLabel: string;
  snapshotCourseCode: string;
  snapshotCourseName: string;
  snapshotDegreeType: CourseDegreeType;
  durationSemesters: number;
  status: CurriculumStatus;
  clonedFromCurriculumId: number | null;
  sourceCentralCurriculumId?: number | null;
  sourceSchemeLabel?: string | null;
  publishedAt: string | null;
  archivedAt: string | null;
  version: number;
  createdAt: string;
  updatedAt: string;
}

export interface CourseSummaryResponse {
  id: number;
  code: string;
  name: string;
  degreeType: CourseDegreeType;
  durationSemesters: number;
  status: AcademicRecordStatus;
  centralCourseId?: number | null;
  sourceUniversityId?: number | null;
  sourceUniversityCode?: string | null;
  sourceUniversityName?: string | null;
  adoptedAt?: string | null;
  version: number;
  createdAt: string;
  updatedAt: string;
}

export interface CourseDetailResponse extends CourseSummaryResponse {
  curricula: CurriculumSummaryResponse[];
}

export interface SubjectResponse {
  id: number;
  code: string;
  name: string;
  defaultUnitType: AcademicUnitType;
  status: AcademicRecordStatus;
  centralSubjectId?: number | null;
  officialSubjectCode?: string | null;
  version: number;
  createdAt: string;
  updatedAt: string;
}

export interface ElectiveGroupResponse {
  id: number;
  semesterId: number;
  code: string;
  name: string;
  minSelectCount: number;
  maxSelectCount: number;
  requiredCredits: number;
  version: number;
  createdAt: string;
  updatedAt: string;
}

export type CustomizationOrigin = 'OFFICIAL_ADOPTED' | 'LOCAL_CUSTOM' | 'DEVIATION_AUTHORIZED';

export interface CurriculumSubjectResponse {
  id: number;
  semesterId: number;
  subjectId: number;
  electiveGroupId: number | null;
  assignmentCode: string | null;
  assignmentName?: string | null;
  snapshotSubjectCode: string;
  snapshotSubjectName: string;
  effectiveCode: string;
  effectiveName?: string;
  unitType: AcademicUnitType;
  requirementType: CurriculumRequirementType;
  credits: number;
  maxMarks: number | null;
  passingMarks: number | null;
  displayOrder: number;
  sourceCentralCsId?: number | null;
  centralSubjectId?: number | null;
  officialSubjectCode?: string | null;
  officialSubjectName?: string | null;
  officialCredits?: number | null;
  officialMaxMarks?: number | null;
  officialPassingMarks?: number | null;
  isMandatoryOfficial?: boolean;
  customizationOrigin?: CustomizationOrigin;
  version: number;
  createdAt: string;
  updatedAt: string;
}

export interface SemesterCreditSummary {
  coreCredits: number;
  requiredElectiveCredits: number;
  availableElectiveCredits: number;
  totalRequiredCredits: number;
}

export interface SemesterDetailResponse {
  id: number;
  curriculumId: number;
  semesterNumber: number;
  name: string;
  version: number;
  createdAt: string;
  updatedAt: string;
  electiveGroups: ElectiveGroupResponse[];
  subjects: CurriculumSubjectResponse[];
  creditSummary: SemesterCreditSummary | null;
}

export interface CurriculumCreditSummary {
  totalCoreCredits: number;
  totalRequiredElectiveCredits: number;
  totalAvailableElectiveCredits: number;
  totalRequiredCredits: number;
}

export interface CurriculumDetailResponse {
  id: number;
  courseId: number;
  versionNumber: number;
  versionLabel: string;
  snapshotCourseCode: string;
  snapshotCourseName: string;
  snapshotDegreeType: CourseDegreeType;
  durationSemesters: number;
  status: CurriculumStatus;
  clonedFromCurriculumId: number | null;
  sourceCentralCurriculumId?: number | null;
  sourceSchemeLabel?: string | null;
  publishedAt: string | null;
  archivedAt: string | null;
  version: number;
  createdAt: string;
  updatedAt: string;
  semesters: SemesterDetailResponse[];
  creditSummary: CurriculumCreditSummary;
}

export interface CurriculumMutationResponse<T> {
  curriculumId: number;
  curriculumVersion: number;
  data: T;
  creditSummary: CurriculumCreditSummary;
}

export interface CourseListParams {
  search?: string;
  status?: AcademicRecordStatus | '';
  degreeType?: CourseDegreeType | '';
  page?: number;
  size?: number;
}

export interface SubjectListParams {
  search?: string;
  unitType?: AcademicUnitType | '';
  status?: AcademicRecordStatus | '';
  page?: number;
  size?: number;
}

export type CoursePageResponse = PageResponse<CourseSummaryResponse>;
export type SubjectPageResponse = PageResponse<SubjectResponse>;

export interface CreateCourseRequest {
  code: string;
  name: string;
  degreeType: CourseDegreeType;
  durationSemesters: number;
}

export interface UpdateCourseRequest extends CreateCourseRequest {
  expectedVersion: number;
}

export interface UpdateAcademicStatusRequest {
  status: AcademicRecordStatus;
  expectedVersion: number;
}

export interface CreateSubjectRequest {
  code: string;
  name: string;
  defaultUnitType: AcademicUnitType;
}

export interface UpdateSubjectRequest extends CreateSubjectRequest {
  expectedVersion: number;
}

export interface CreateCurriculumRequest {
  versionLabel: string;
}

export interface UpdateCurriculumRequest {
  versionLabel: string;
  durationSemesters: number;
  expectedCurriculumVersion: number;
}

export interface CloneCurriculumRequest {
  versionLabel: string;
  expectedSourceVersion?: number;
}

export interface CurriculumVersionRequest {
  expectedCurriculumVersion: number;
}

export interface CreateSemesterRequest {
  semesterNumber: number;
  name: string;
  expectedCurriculumVersion: number;
}

export interface UpdateSemesterRequest extends CreateSemesterRequest {
  expectedVersion: number;
}

export interface CreateElectiveGroupRequest {
  code: string;
  name: string;
  minSelectCount: number;
  maxSelectCount: number;
  requiredCredits: number;
  expectedCurriculumVersion: number;
}

export interface UpdateElectiveGroupRequest extends CreateElectiveGroupRequest {
  expectedVersion: number;
}

export interface CreateCurriculumSubjectRequest {
  subjectId: number;
  assignmentCode: string | null;
  assignmentName?: string | null;
  unitType: AcademicUnitType;
  requirementType: CurriculumRequirementType;
  electiveGroupId: number | null;
  credits: number;
  maxMarks: number | null;
  passingMarks: number | null;
  displayOrder: number;
  expectedCurriculumVersion: number;
}

export interface InlineCreateCurriculumSubjectRequest {
  subjectCode: string;
  subjectName: string;
  defaultUnitType: AcademicUnitType;
  assignmentCode: string | null;
  assignmentName?: string | null;
  unitType: AcademicUnitType;
  requirementType: CurriculumRequirementType;
  electiveGroupId: number | null;
  credits: number;
  maxMarks: number | null;
  passingMarks: number | null;
  displayOrder: number;
  expectedCurriculumVersion: number;
}

export interface InlineReplaceCurriculumSubjectRequest extends InlineCreateCurriculumSubjectRequest {
  expectedVersion: number;
}

export interface UpdateCurriculumSubjectRequest {
  replacementSubjectId?: number | null;
  assignmentCode: string | null;
  assignmentName?: string | null;
  unitType: AcademicUnitType;
  requirementType: CurriculumRequirementType;
  electiveGroupId: number | null;
  credits: number;
  maxMarks: number | null;
  passingMarks: number | null;
  displayOrder: number;
  expectedCurriculumVersion: number;
  expectedVersion: number;
}

export interface CentralCatalogListParams {
  search?: string;
  degreeType?: CourseDegreeType | '';
  courseFamily?: string;
}

export interface CentralCatalogDiscoveryResponse {
  course: CentralCourseResponse;
  publishedTemplates: CentralCurriculumSummaryResponse[];
}

export interface AdoptCourseRequest {
  centralCourseId: number;
  centralCurriculumId: number;
}

export interface AdoptTemplateRequest {
  centralCurriculumId: number;
  versionLabel?: string | null;
}
