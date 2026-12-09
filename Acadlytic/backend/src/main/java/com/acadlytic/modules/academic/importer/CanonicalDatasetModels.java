package com.acadlytic.modules.academic.importer;

import com.acadlytic.modules.academic.entity.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Collections;
import java.util.Map;

public final class CanonicalDatasetModels {

    private CanonicalDatasetModels() {}

    public enum ImportMode {
        DRY_RUN,
        EXECUTE
    }

    public enum OperationType {
        CREATE,
        SKIP_IDENTICAL,
        REJECT_CONFLICT
    }

    public record Manifest(
            String schemaVersion,
            String datasetId,
            Integer releaseVersion,
            String academicCertificationRef,
            String universityCode,
            String releaseType,
            String status,
            @com.fasterxml.jackson.annotation.JsonProperty(required = true) boolean synthetic,
            List<String> includedFiles,
            Map<String, String> checksums
    ) {
        public Manifest {
            includedFiles = immutable(includedFiles);
            checksums = checksums == null ? null : Collections.unmodifiableMap(new LinkedHashMap<>(checksums));
        }
    }

    public record SourcesFile(
            String schemaVersion,
            String universityCode,
            List<SourceEntry> sources
    ) { public SourcesFile { sources = immutable(sources); } }

    public record SourceEntry(
            String sourceId,
            String publishingAuthority,
            String title,
            String url,
            String academicYear,
            String dateAccessed
    ) {}

    public record UniversityFile(
            String schemaVersion,
            UniversityPayload v14Fields
    ) {}

    public record UniversityPayload(
            String code,
            String name,
            String shortName,
            String location,
            UniversityType universityType,
            AcademicRecordStatus status,
            List<String> sourceRefs
    ) { public UniversityPayload { sourceRefs = immutable(sourceRefs); } }

    public record CoursesFile(
            String schemaVersion,
            String universityCode,
            List<CoursePayload> courses
    ) { public CoursesFile { courses = immutable(courses); } }

    public record CoursePayload(
            String code,
            String name,
            CourseDegreeType degreeType,
            String courseFamily,
            String variantName,
            CentralCourseOfferingScope offeringScope,
            Integer durationSemesters,
            AcademicRecordStatus status,
            List<String> sourceRefs
    ) { public CoursePayload { sourceRefs = immutable(sourceRefs); } }

    public record SubjectsFile(
            String schemaVersion,
            String universityCode,
            List<SubjectPayload> subjects
    ) { public SubjectsFile { subjects = immutable(subjects); } }

    public record SubjectPayload(
            String officialCode,
            String officialName,
            String contextKey,
            AcademicUnitType defaultUnitType,
            AcademicRecordStatus status,
            List<String> sourceRefs
    ) { public SubjectPayload { sourceRefs = immutable(sourceRefs); } }

    public record CurriculumFile(
            String schemaVersion,
            String universityCode,
            String courseCode,
            Integer versionNumber,
            String versionLabel,
            String schemeLabel,
            String academicYearRef,
            Integer durationSemesters,
            String syllabusSourceTitle,
            String syllabusSourceUrl,
            List<String> sourceRefs,
            List<SemesterPayload> semesters
    ) { public CurriculumFile { sourceRefs = immutable(sourceRefs); semesters = immutable(semesters); } }

    public record SemesterPayload(
            Integer semesterNumber,
            String name,
            List<ElectiveGroupPayload> electiveGroups,
            List<AssignmentPayload> assignments
    ) { public SemesterPayload { electiveGroups = immutable(electiveGroups); assignments = immutable(assignments); } }

    public record ElectiveGroupPayload(
            String code,
            String name,
            Integer minSelectCount,
            Integer maxSelectCount,
            BigDecimal requiredCredits
    ) {}

    public record AssignmentPayload(
            String officialSubjectCode,
            String contextKey,
            String officialAssignmentCode,
            String officialSubjectName,
            AcademicUnitType unitType,
            CurriculumRequirementType requirementType,
            Boolean isMandatoryOfficial,
            BigDecimal credits,
            BigDecimal maxMarks,
            BigDecimal passingMarks,
            String electiveGroupCode,
            Integer displayOrder
    ) {}

    public record TrustedExecutionAuthorization(
            String operatorId,
            String authorizationRef,
            String expectedDatasetFingerprint,
            String expectedTargetSchema,
            ImportMode authorizedMode,
            Instant expiresAt,
            String backupEvidenceRef,
            boolean disposableTestEnvironment
    ) {}

    public record DatasetBundle(
            String datasetFingerprint,
            Manifest manifest,
            UniversityPayload university,
            List<SourceEntry> sources,
            List<CoursePayload> courses,
            List<SubjectPayload> subjects,
            List<CurriculumFile> curricula
    ) {
        public DatasetBundle {
            sources = List.copyOf(sources); courses = List.copyOf(courses);
            subjects = List.copyOf(subjects); curricula = List.copyOf(curricula);
        }
    }

    public record OperationDetail(String entity, String identity, OperationType operation, String reason) {}

    public record ImportReport(
            String datasetId,
            String schemaVersion,
            String universityCode,
            String datasetFingerprint,
            Integer releaseVersion,
            String academicCertificationRef,
            boolean synthetic,
            String verifiedTargetDatabase,
            String operatorId,
            String authorizationRef,
            ImportMode mode,
            boolean valid,
            List<String> validationErrors,
            Map<String, Map<OperationType, Integer>> operationsByEntity,
            List<String> conflicts,
            String transactionOutcome,
            String authorizationOutcome,
            List<OperationDetail> plannedOperations,
            List<OperationDetail> actualOperations,
            List<String> warnings
    ) {
        public ImportReport {
            validationErrors = List.copyOf(validationErrors);
            conflicts = List.copyOf(conflicts);
            Map<String, Map<OperationType, Integer>> frozen = new LinkedHashMap<>();
            operationsByEntity.forEach((k, v) -> frozen.put(k, Collections.unmodifiableMap(new LinkedHashMap<>(v))));
            operationsByEntity = Collections.unmodifiableMap(frozen);
            plannedOperations = List.copyOf(plannedOperations);
            actualOperations = List.copyOf(actualOperations);
            warnings = List.copyOf(warnings);
        }
    }

    private static <T> List<T> immutable(List<T> list) { return list == null ? null : List.copyOf(list); }
}
