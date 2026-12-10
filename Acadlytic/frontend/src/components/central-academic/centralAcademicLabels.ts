import { isApiError } from '@/services/api';
import type { AcademicRecordStatus, AcademicUnitType, CourseDegreeType, CurriculumRequirementType, CurriculumStatus } from '@/types/academic';
import type {
  CentralCourseOfferingScope,
  CentralTemplateVerificationStatus,
  DeviationAuthorizationStatus,
  DeviationTargetField,
  UniversityType,
} from '@/types/centralAcademic';

export const UNIVERSITY_TYPE_LABELS: Record<UniversityType, string> = {
  STATE: 'State University',
  CENTRAL: 'Central University',
  DEEMED: 'Deemed University',
  PRIVATE: 'Private University',
  AUTONOMOUS: 'Autonomous',
  OTHER: 'Other',
};

export const OFFERING_SCOPE_LABELS: Record<CentralCourseOfferingScope, string> = {
  AFFILIATED_COLLEGE: 'Affiliated College',
  CAMPUS_ONLY: 'Campus Only',
  AUTONOMOUS: 'Autonomous',
  ALL: 'All Institutions',
};

export const DEGREE_TYPE_LABELS: Record<CourseDegreeType, string> = {
  UG: 'Undergraduate (UG)',
  PG: 'Postgraduate (PG)',
  DIPLOMA: 'Diploma',
  CERTIFICATE: 'Certificate',
};

export const UNIT_TYPE_LABELS: Record<AcademicUnitType, string> = {
  THEORY: 'Theory',
  PRACTICAL: 'Practical',
  LAB: 'Lab',
  PROJECT: 'Project',
  SEMINAR: 'Seminar',
};

export const REQUIREMENT_TYPE_LABELS: Record<CurriculumRequirementType, string> = {
  CORE: 'Core',
  ELECTIVE: 'Elective',
  NON_CREDIT: 'Non-Credit',
};

export const CURRICULUM_STATUS_LABELS: Record<CurriculumStatus, string> = {
  DRAFT: 'Draft',
  PUBLISHED: 'Published',
  ARCHIVED: 'Archived',
};

export const VERIFICATION_STATUS_LABELS: Record<CentralTemplateVerificationStatus, string> = {
  UNVERIFIED: 'Unverified',
  PLATFORM_DEFAULT: 'Platform Default',
  VERIFIED_OFFICIAL: 'Verified Official',
};

export const RECORD_STATUS_LABELS: Record<AcademicRecordStatus, string> = {
  ACTIVE: 'Active',
  INACTIVE: 'Inactive',
};

export const DEVIATION_FIELD_LABELS: Record<DeviationTargetField, string> = {
  CREDITS: 'Credits',
  MAX_MARKS: 'Maximum Marks',
  PASSING_MARKS: 'Passing Marks',
};

export const DEVIATION_STATUS_LABELS: Record<DeviationAuthorizationStatus, string> = {
  ACTIVE: 'Active',
  CONSUMED: 'Consumed',
  REVOKED: 'Revoked',
};

export function formatSemestersDuration(semesters: number): string {
  if (semesters % 2 === 0 && semesters >= 2) {
    const years = semesters / 2;
    return `${years} ${years === 1 ? 'Year' : 'Years'} (${semesters} Semesters)`;
  }
  return `${semesters} ${semesters === 1 ? 'Semester' : 'Semesters'}`;
}

export function getCentralAcademicErrorMessage(
  err: unknown,
  fallback = 'Operation failed. Please try again.'
): string {
  if (isApiError(err)) {
    return err.message || fallback;
  }
  if (err instanceof Error && err.message) {
    return err.message;
  }
  return fallback;
}
