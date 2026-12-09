package com.acadlytic.modules.academic.importer;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;
import com.acadlytic.modules.academic.importer.CanonicalDatasetModels.*;
import com.acadlytic.modules.academic.service.ElectiveFeasibilityValidator;

import java.math.BigDecimal;
import java.util.*;

public class DatasetContractValidator {

    private static final String SUPPORTED_SCHEMA = "1.0.0";
    private static final Set<String> ALLOWED_STATUSES = Set.of("CANONICAL_READY");
    private static final Set<String> ALLOWED_RELEASE_TYPES = Set.of("UNIVERSITY_ONLY", "DIRECTORY_ONLY", "SUBJECT_CATALOG", "CURRICULUM_FULL", "FULL");

    private final ElectiveFeasibilityValidator electiveFeasibilityValidator = new ElectiveFeasibilityValidator();

    public List<String> validate(DatasetBundle bundle, boolean targetIsSharedDb, Set<String> existingDbCourseCodes, Set<String> existingDbSubjectKeys) {
        List<String> errors = new ArrayList<>();
        Manifest m = bundle.manifest();
        if (isBlank(m.datasetId()) || m.releaseVersion() == null || m.releaseVersion() < 1 || !canonicalCode(m.universityCode())) errors.add("Invalid manifest identity");
        if (bundle.university() != null && !Objects.equals(m.universityCode(), bundle.university().code())) errors.add("Manifest university mismatch");
        if (!m.synthetic() && isBlank(m.academicCertificationRef())) errors.add("Real release requires external academic certification reference (not proof of authorization)");
        boolean hasCourses = !bundle.courses().isEmpty(), hasSubjects = !bundle.subjects().isEmpty(), hasCurricula = !bundle.curricula().isEmpty();
        if (m.releaseType() != null) {
            boolean validShape = switch (m.releaseType()) {
                case "UNIVERSITY_ONLY" -> !hasCourses && !hasSubjects && !hasCurricula;
                case "DIRECTORY_ONLY" -> hasCourses && !hasSubjects && !hasCurricula;
                case "SUBJECT_CATALOG" -> hasSubjects && !hasCurricula;
                case "CURRICULUM_FULL" -> hasCurricula;
                case "FULL" -> hasCourses && hasSubjects && hasCurricula;
                default -> false;
            };
            if (!validShape) errors.add("Payload does not match releaseType");
        }
        if (!SUPPORTED_SCHEMA.equals(m.schemaVersion())) {
            errors.add("Unsupported schemaVersion: " + m.schemaVersion());
        }
        if (m.status() == null || !ALLOWED_STATUSES.contains(m.status())) {
            errors.add("Unsupported readiness status: " + m.status());
        }
        if (m.releaseType() == null || !ALLOWED_RELEASE_TYPES.contains(m.releaseType())) {
            errors.add("Unsupported releaseType: " + m.releaseType());
        }
        if (m.synthetic() && targetIsSharedDb) {
            errors.add("Synthetic dataset cannot be imported into shared database.");
        }

        UniversityPayload u = bundle.university();
        if (u == null || !canonicalCode(u.code()) || u.code().length() > 32 || isBlank(u.name()) || u.name().length() > 200) {
            errors.add("Invalid university code or name.");
        }
        if (u != null && ((u.shortName() != null && u.shortName().length() > 64) || (u.location() != null && u.location().length() > 200))) {
            errors.add("University shortName or location exceeds V14 length.");
        }
        if (u != null && (u.universityType() == null || u.status() == null)) {
            errors.add("University type and status are required.");
        }

        Set<String> sourceIds = new HashSet<>();
        for (SourceEntry se : bundle.sources()) {
            if (isBlank(se.sourceId()) || isBlank(se.title()) || isBlank(se.publishingAuthority()) || !validSourceUrl(se.url()) || !validDate(se.dateAccessed()) || !sourceIds.add(se.sourceId())) {
                errors.add("Invalid or duplicate source entry: " + se.sourceId());
            }
        }
        if (sourceIds.isEmpty()) errors.add("sources.json provenance entries are required");
        if (u != null && !validRefs(u.sourceRefs(), sourceIds)) errors.add("University missing valid sourceRefs");

        Set<String> courseCodes = new HashSet<>();
        for (CoursePayload c : bundle.courses()) {
            String norm = normalize(c.code());
            if (!canonicalCode(c.code()) || c.code().length() > 32 || !courseCodes.add(norm)) {
                errors.add("Invalid or duplicate course code: " + c.code());
            }
            if (isBlank(c.name()) || c.name().length() > 200 || !canonicalCode(c.courseFamily()) || c.courseFamily().length() > 64
                    || (c.variantName() != null && c.variantName().length() > 200)) {
                errors.add("Invalid course name/family/variant for: " + c.code());
            }
            if (c.degreeType() == null || c.offeringScope() == null || c.status() == null || c.durationSemesters() == null || (c.durationSemesters() <= 0 || c.durationSemesters() > 20)) {
                errors.add("Missing required enum or invalid durationSemesters for: " + c.code());
            }
            if (!validRefs(c.sourceRefs(), sourceIds)) {
                errors.add("Course missing valid sourceRefs: " + c.code());
            }
        }

        Set<String> subjectKeys = new HashSet<>();
        for (SubjectPayload s : bundle.subjects()) {
            String key = normalize(s.officialCode()) + "::" + normalize(s.contextKey());
            if (!canonicalCode(s.officialCode()) || s.officialCode().length() > 32 || !canonicalCode(s.contextKey()) || s.contextKey().length() > 64
                    || isBlank(s.officialName()) || s.officialName().length() > 200 || s.defaultUnitType() == null || s.status() == null) {
                errors.add("Invalid subject fields: " + s.officialCode());
            }
            if (!validRefs(s.sourceRefs(), sourceIds)) errors.add("Subject missing valid sourceRefs: " + key);
            if (!subjectKeys.add(key)) {
                errors.add("Duplicate subject identity: " + key);
            }
        }

        Set<String> availableCourses = new HashSet<>(courseCodes);
        if (existingDbCourseCodes != null) availableCourses.addAll(existingDbCourseCodes);
        Set<String> availableSubjects = new HashSet<>(subjectKeys);
        if (existingDbSubjectKeys != null) availableSubjects.addAll(existingDbSubjectKeys);

        Set<String> curriculumKeys = new HashSet<>();

        for (CurriculumFile cur : bundle.curricula()) {
            List<ElectiveFeasibilityValidator.ElectiveGroupCheckInput> electiveChecks = new ArrayList<>();
            int previousErrorCount = errors.size();
            if (!SUPPORTED_SCHEMA.equals(cur.schemaVersion()) || !Objects.equals(m.universityCode(), cur.universityCode())) errors.add("Curriculum schema or university mismatch");
            String normCourse = normalize(cur.courseCode());
            if (!canonicalCode(cur.courseCode()) || !availableCourses.contains(normCourse)) {
                errors.add("Curriculum references unknown courseCode: " + cur.courseCode());
            }
            if (cur.versionNumber() == null || cur.versionNumber() < 1 || isBlank(cur.versionLabel()) || cur.versionLabel().length() > 64
                    || isBlank(cur.schemeLabel()) || cur.schemeLabel().length() > 64
                    || (cur.academicYearRef() != null && cur.academicYearRef().length() > 64)) {
                errors.add("Invalid curriculum versionNumber/versionLabel/schemeLabel for: " + cur.courseCode());
            }
            if (!curriculumKeys.add(normCourse + "::" + cur.versionNumber())) {
                errors.add("Duplicate curriculum versionNumber: " + cur.courseCode() + " v" + cur.versionNumber());
            }
            if (!validRefs(cur.sourceRefs(), sourceIds)) {
                errors.add("Curriculum missing valid sourceRefs: " + cur.courseCode());
            }
            if (cur.sourceRefs() != null && bundle.sources().stream().noneMatch(src -> cur.sourceRefs().contains(src.sourceId())
                    && Objects.equals(src.title(), cur.syllabusSourceTitle()) && Objects.equals(src.url(), cur.syllabusSourceUrl()))) errors.add("Curriculum primary syllabus source must match a referenced source");
            if ((cur.syllabusSourceTitle() != null && cur.syllabusSourceTitle().length() > 255)
                    || (cur.syllabusSourceUrl() != null && cur.syllabusSourceUrl().length() > 512)) errors.add("Invalid syllabus source length");
            if (cur.semesters() == null || cur.durationSemesters() == null || cur.durationSemesters() < 1 || cur.durationSemesters() > 20 || cur.semesters().size() != cur.durationSemesters()) {
                errors.add("Incomplete semester count for curriculum: " + cur.courseCode());
                continue;
            }
            for (int i = 0; i < cur.semesters().size(); i++) {
                SemesterPayload sem = cur.semesters().get(i);
                if (sem.semesterNumber() == null || sem.semesterNumber() != i + 1 || isBlank(sem.name()) || sem.name().length() > 100) {
                    errors.add("Invalid semester number or name in " + cur.courseCode());
                }
                Map<String, ElectiveGroupPayload> groupMap = new LinkedHashMap<>();
                Map<String, List<BigDecimal>> groupOptionCredits = new LinkedHashMap<>();
                if (sem.electiveGroups() != null) {
                    for (ElectiveGroupPayload eg : sem.electiveGroups()) {
                        if (!canonicalCode(eg.code()) || eg.code().length() > 32 || isBlank(eg.name()) || eg.name().length() > 120) {
                            errors.add("Invalid elective group code/name: " + eg.code());
                        }
                        if (eg.minSelectCount() == null || eg.maxSelectCount() == null || eg.minSelectCount() < 1 || eg.maxSelectCount() < eg.minSelectCount()
                                || !decimal(eg.requiredCredits(), "999.99", false)) errors.add("Invalid elective group bounds/credits: " + eg.code());
                        if (!groupMap.containsKey(eg.code())) {
                            groupMap.put(eg.code(), eg);
                            groupOptionCredits.put(eg.code(), new ArrayList<>());
                        } else {
                            errors.add("Duplicate elective group code in semester: " + eg.code());
                        }
                    }
                }
                if (sem.assignments() == null || sem.assignments().isEmpty()) {
                    errors.add("Empty assignments in semester " + (i + 1) + " of " + cur.courseCode());
                    continue;
                }
                Set<String> seenAssignments = new HashSet<>();
                Set<String> effectiveCodes = new HashSet<>();
                for (AssignmentPayload a : sem.assignments()) {
                    String skey = normalize(a.officialSubjectCode()) + "::" + normalize(a.contextKey());
                    if (!canonicalCode(a.officialSubjectCode()) || a.officialSubjectCode().length() > 32 || !canonicalCode(a.contextKey()) || a.contextKey().length() > 64
                            || isBlank(a.officialSubjectName()) || a.officialSubjectName().length() > 200
                            || (a.officialAssignmentCode() != null && (!canonicalCode(a.officialAssignmentCode()) || a.officialAssignmentCode().length() > 32))) errors.add("Invalid assignment identity/name");
                    if (!effectiveCodes.add(normalize(a.officialAssignmentCode() == null ? a.officialSubjectCode() : a.officialAssignmentCode()))) errors.add("Duplicate effective assignment code");
                    if (!availableSubjects.contains(skey)) {
                        errors.add("Assignment references unknown subject: " + skey);
                    }
                    if (!seenAssignments.add(skey)) {
                        errors.add("Duplicate assignment in semester " + (i + 1) + ": " + skey);
                    }
                    if (a.unitType() == null || a.requirementType() == null || a.isMandatoryOfficial() == null
                            || a.displayOrder() == null || a.displayOrder() < 1) {
                        errors.add("Missing unitType/requirementType/isMandatoryOfficial/displayOrder for: " + a.officialSubjectCode());
                    }
                    if (a.credits() == null || a.credits().compareTo(BigDecimal.ZERO) < 0
                            || a.credits().compareTo(new BigDecimal("99.99")) > 0 || a.credits().scale() > 2) {
                        errors.add("Invalid credits for assignment: " + a.officialSubjectCode());
                    }
                    if (a.requirementType() == CurriculumRequirementType.NON_CREDIT && a.credits() != null && a.credits().signum() != 0) errors.add("NON_CREDIT assignment must have zero credits");
                    if (a.maxMarks() != null && !decimal(a.maxMarks(), "9999.99", true)) {
                        errors.add("Invalid maxMarks for assignment: " + a.officialSubjectCode());
                    }
                    if (a.passingMarks() != null && (a.maxMarks() == null || !decimal(a.passingMarks(), "9999.99", false)
                            || (a.maxMarks() != null && a.passingMarks().compareTo(a.maxMarks()) > 0))) {
                        errors.add("Invalid passingMarks for assignment: " + a.officialSubjectCode());
                    }
                    if (a.requirementType() != CurriculumRequirementType.ELECTIVE && a.electiveGroupCode() != null) errors.add("Non-elective assignment has elective group");
                    if (a.requirementType() == CurriculumRequirementType.ELECTIVE) {
                        if (isBlank(a.electiveGroupCode()) || !groupMap.containsKey(a.electiveGroupCode())) {
                            errors.add("Elective assignment missing valid electiveGroupCode: " + a.officialSubjectCode());
                        } else if (a.credits() != null) {
                            groupOptionCredits.get(a.electiveGroupCode()).add(a.credits());
                        }
                    }
                }
                for (Map.Entry<String, ElectiveGroupPayload> e : groupMap.entrySet()) {
                    ElectiveGroupPayload eg = e.getValue();
                    electiveChecks.add(new ElectiveFeasibilityValidator.ElectiveGroupCheckInput(
                            "Semester " + (i + 1), eg.code(),
                            eg.minSelectCount() != null ? eg.minSelectCount() : 0,
                            eg.maxSelectCount() != null ? eg.maxSelectCount() : 0,
                            eg.requiredCredits() != null ? eg.requiredCredits() : BigDecimal.ZERO,
                            groupOptionCredits.get(e.getKey())
                    ));
                }
            }
            if (!electiveChecks.isEmpty() && errors.size() == previousErrorCount) {
                try {
                    electiveFeasibilityValidator.validatePublicationGroups(electiveChecks);
                } catch (AppException ex) {
                    errors.add("Elective feasibility failed: " + ex.getMessage());
                }
            }
        }
        return errors;
    }

    private static boolean validRefs(List<String> refs, Set<String> sourceIds) {
        return refs != null && !refs.isEmpty() && new HashSet<>(refs).size() == refs.size() && sourceIds.containsAll(refs);
    }

    private static boolean validDate(String s) {
        try { java.time.LocalDate.parse(s); return true; } catch (RuntimeException ex) { return false; }
    }

    private static boolean validSourceUrl(String s) {
        try {
            java.net.URI uri = java.net.URI.create(s);
            return ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme())) && uri.getHost() != null && uri.getUserInfo() == null;
        } catch (RuntimeException ex) { return false; }
    }

    private static boolean canonicalCode(String s) {
        return s != null && !s.isBlank() && s.equals(normalize(s)) && !s.contains("::");
    }

    private static boolean decimal(BigDecimal n, String max, boolean positive) {
        return n != null && n.scale() <= 2 && n.compareTo(new BigDecimal(max)) <= 0 && (positive ? n.signum() > 0 : n.signum() >= 0);
    }

    private static String normalize(String s) {
        return s == null ? "" : s.trim().toUpperCase(Locale.ROOT);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
