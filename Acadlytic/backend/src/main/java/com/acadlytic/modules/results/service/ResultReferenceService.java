package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.*;
import com.acadlytic.modules.results.repository.ResultReferenceRepository;
import com.acadlytic.security.SecurityContextService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import static com.acadlytic.modules.results.repository.ResultReferenceRepository.Resource;
import static com.acadlytic.modules.results.repository.ResultReferenceRepository.Resource.*;
import static com.acadlytic.modules.results.repository.ResultReferenceRepository.params;
import static com.acadlytic.modules.results.repository.ResultReferenceRepository.response;

@Service
@Transactional(readOnly = true)
public class ResultReferenceService {
    private static final String OVERLAP =
            " AND (:last IS NULL OR valid_from<=:last) AND (valid_to IS NULL OR valid_to>=:first)";
    private static final String EFFECTIVE = " AND valid_from<=:day AND (valid_to IS NULL OR valid_to>=:day)";
    private static final String SCOPE_MATCH = """
             AND (curriculum_id IS NULL OR curriculum_id=:curriculum)
             AND (batch_id IS NULL OR batch_id=:batch)
             AND (academic_year_id IS NULL OR academic_year_id=:year)
            """;

    private final ResultReferenceRepository repository;
    private final AcademicTenantSupport tenant;
    private final SecurityContextService security;

    public ResultReferenceService(ResultReferenceRepository repository, AcademicTenantSupport tenant,
                                  SecurityContextService security) {
        this.repository = repository;
        this.tenant = tenant;
        this.security = security;
    }

    public Page list(Resource resource, Long contextId, int page, int size) {
        long college = tenant.requireEligibleCollegeForRead().getId();
        String from = "FROM " + resource.table() + " WHERE college_id=:c";
        Map<String, Object> filters = params("c", college);
        if (contextId != null) {
            repository.require(EXAM_CONTEXT.table(), college, contextId);
            from += " AND exam_context_id=:context";
            filters.put("context", contextId);
        }
        Page result = repository.page("*", from, "id DESC", filters, page, size);
        return new Page(result.items().stream().map(ResultReferenceRepository::response).toList(),
                page, size, result.totalElements());
    }

    public Page enrollmentOptions(long examContextId, String search, int page, int size) {
        long college = tenant.requireEligibleCollegeForRead().getId();
        Map<String, Object> exam = repository.require(EXAM_CONTEXT.table(), college, examContextId);
        return repository.page("""
                e.id AS enrollmentId, s.id AS studentId, s.student_code AS studentCode,
                s.full_name AS studentName, e.hall_ticket_number AS hallTicketNumber,
                EXISTS (SELECT 1 FROM student_semester_enrollments p WHERE p.college_id=e.college_id
                         AND p.enrollment_id=e.id AND p.semester_id=:semester) AS hasHistoricalPlacement
                """, """
                FROM student_enrollments e JOIN students s ON s.id=e.student_id AND s.college_id=e.college_id
                WHERE e.college_id=:c AND e.batch_id=:batch AND e.lifecycle_status<>'DRAFT'
                  AND (:search IS NULL OR s.student_code=:search OR e.hall_ticket_number=:search)
                """, "e.id", params("c", college, "batch", exam.get("batch_id"), "semester", exam.get("semester_id"),
                "search", search), page, size);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> createAuthority(Authority request, HttpServletRequest http) {
        long college = lock(true);
        return create(AUTHORITY, college, params("code", code(request.code()), "name", request.name().trim(),
                "kind", request.kind().name()), request.evidence(), http);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> createRegulation(Regulation request, HttpServletRequest http) {
        long college = lock(true);
        repository.require(AUTHORITY.table(), college, request.authorityId());
        return create(REGULATION, college, params("authority_id", request.authorityId(), "code", code(request.code()),
                "revision", request.revision(), "name", request.name().trim()), request.evidence(), http);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> createScope(AuthorityScope request, HttpServletRequest http) {
        long college = lock(true);
        dateRange(request.validFrom(), request.validTo());
        repository.require(REGULATION.table(), college, request.regulationId());
        checkAcademicScope(college, request.courseId(), request.curriculumId(), request.batchId(),
                request.academicYearId());
        Long curriculum = effectiveCurriculum(college, request.curriculumId(), request.batchId());
        if (request.supersedesId() != null) {
            Map<String, Object> old = repository.require(AUTHORITY_SCOPE.table(), college, request.supersedesId());
            requireMatch(old, "course_id", request.courseId());
            requireMatch(old, "curriculum_id", curriculum);
            requireMatch(old, "batch_id", request.batchId());
            requireMatch(old, "academic_year_id", request.academicYearId());
            if (!repository.query("""
                    SELECT id FROM result_exam_context WHERE college_id=:c AND authority_scope_id=:id
                      AND exam_date>=:first LIMIT 1
                    """, params("c", college, "id", request.supersedesId(), "first", request.validFrom())).isEmpty()) {
                throw conflict("RESULT_SCOPE_REFERENCED", "Existing examination contexts protect this effective range.");
            }
            if (!repository.query("""
                    SELECT id FROM result_subject_equivalence WHERE college_id=:c AND authority_scope_id=:id
                      AND (valid_to IS NULL OR valid_to>=:first) LIMIT 1
                    """, params("c", college, "id", request.supersedesId(), "first", request.validFrom())).isEmpty()) {
                throw conflict("RESULT_SCOPE_REFERENCED", "Existing equivalences protect this effective range.");
            }
            supersede(AUTHORITY_SCOPE, college, old, request.validFrom(), request.expectedVersion());
        } else {
            checkNewVersion(request.expectedVersion());
        }
        checkConflict("""
                SELECT id FROM result_authority_scope WHERE college_id=:c AND course_id=:course
                  AND (curriculum_id IS NULL OR :curriculum IS NULL OR curriculum_id=:curriculum)
                  AND (batch_id IS NULL OR :batch IS NULL OR batch_id=:batch)
                  AND (academic_year_id IS NULL OR :year IS NULL OR academic_year_id=:year)
                """ + OVERLAP, params("c", college, "course", request.courseId(), "curriculum", curriculum,
                "batch", request.batchId(), "year", request.academicYearId(), "first", request.validFrom(),
                "last", request.validTo()), "RESULT_SCOPE_OVERLAP");
        return create(AUTHORITY_SCOPE, college, params("regulation_id", request.regulationId(),
                "course_id", request.courseId(), "curriculum_id", curriculum, "batch_id", request.batchId(),
                "academic_year_id", request.academicYearId(), "valid_from", request.validFrom(),
                "valid_to", request.validTo(), "supersedes_id", request.supersedesId()), request.evidence(), http);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> createIdentifier(ExternalIdentifier request, HttpServletRequest http) {
        long college = lock(true);
        dateRange(request.validFrom(), request.validTo());
        repository.require(AUTHORITY.table(), college, request.authorityId());
        Map<String, Object> enrollment = enrollment(college, request.enrollmentId());
        if (request.examContextId() != null) {
            Map<String, Object> exam = repository.require(EXAM_CONTEXT.table(), college, request.examContextId());
            requireMatch(enrollment, "batch_id", exam.get("batch_id"));
            requireMatch(regulation(college, repository.require(AUTHORITY_SCOPE.table(), college,
                    number(exam, "authority_scope_id"))), "authority_id", request.authorityId());
        }
        String namespace = code(request.namespace());
        String normalized = request.originalValue().strip(); // Exact, case-sensitive issuer token.
        if (request.supersedesId() != null) {
            Map<String, Object> old = repository.require(EXTERNAL_IDENTIFIER.table(), college, request.supersedesId());
            requireMatch(old, "authority_id", request.authorityId());
            requireMatch(old, "enrollment_id", request.enrollmentId());
            requireMatch(old, "exam_context_id", request.examContextId());
            requireMatch(old, "namespace", namespace);
            supersede(EXTERNAL_IDENTIFIER, college, old, request.validFrom(), request.expectedVersion());
        } else {
            checkNewVersion(request.expectedVersion());
        }
        checkConflict("""
                SELECT id FROM result_external_identifier WHERE college_id=:c AND authority_id=:authority
                  AND namespace=:namespace AND normalized_value=:value
                  AND (exam_context_id IS NULL OR :context IS NULL OR exam_context_id=:context)
                """ + OVERLAP, params("c", college, "authority", request.authorityId(), "namespace", namespace,
                "value", normalized, "context", request.examContextId(), "first", request.validFrom(),
                "last", request.validTo()), "RESULT_IDENTIFIER_OVERLAP");
        return create(EXTERNAL_IDENTIFIER, college, params("authority_id", request.authorityId(),
                "enrollment_id", request.enrollmentId(), "exam_context_id", request.examContextId(),
                "namespace", namespace, "original_value", request.originalValue(), "normalized_value", normalized,
                "historical_alias", request.historicalAlias(), "valid_from", request.validFrom(),
                "valid_to", request.validTo(), "supersedes_id", request.supersedesId()), request.evidence(), http);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> createEquivalence(SubjectEquivalence request, HttpServletRequest http) {
        long college = lock(true);
        dateRange(request.validFrom(), request.validTo());
        Map<String, Object> scope = repository.require(AUTHORITY_SCOPE.table(), college, request.authorityScopeId());
        Map<String, Object> source = assignment(college, request.sourceAssignmentId(), number(scope, "course_id"));
        Map<String, Object> target = assignment(college, request.targetAssignmentId(), number(scope, "course_id"));
        if (request.sourceAssignmentId().equals(request.targetAssignmentId())) {
            throw invalid("An equivalence requires distinct directional assignments.");
        }
        if (scope.get("curriculum_id") != null) {
            requireMatch(target, "curriculum_id", scope.get("curriculum_id"));
        }
        if (scope.get("batch_id") != null) {
            Map<String, Object> batch = repository.require("course_batches", college, number(scope, "batch_id"));
            requireMatch(target, "curriculum_id", batch.get("curriculum_id"));
        }
        LocalDate scopeEnd = date(scope, "valid_to");
        if (request.validFrom().isBefore(date(scope, "valid_from"))
                || (scopeEnd != null && (request.validTo() == null || request.validTo().isAfter(scopeEnd)))) {
            throw invalid("Equivalence dates must fall within the authority scope.");
        }
        checkConflict("""
                SELECT id FROM result_subject_equivalence WHERE college_id=:c AND authority_scope_id=:scope
                  AND source_assignment_id=:source
                """ + OVERLAP, params("c", college, "scope", request.authorityScopeId(),
                "source", source.get("id"), "first", request.validFrom(), "last", request.validTo()),
                "RESULT_EQUIVALENCE_OVERLAP");
        return create(SUBJECT_EQUIVALENCE, college, params("authority_scope_id", request.authorityScopeId(),
                "source_assignment_id", source.get("id"), "target_assignment_id", target.get("id"),
                "valid_from", request.validFrom(), "valid_to", request.validTo()), request.evidence(), http);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> createExam(ExamContext request, HttpServletRequest http) {
        long college = lock(false);
        Map<String, Object> batch = repository.require("course_batches", college, request.batchId());
        Map<String, Object> semester = repository.require("semesters", college, request.semesterId());
        Map<String, Object> period = repository.require("academic_years", college, request.academicYearId());
        requireMatch(semester, "curriculum_id", batch.get("curriculum_id"));
        if (request.examDate().isBefore(date(period, "start_date")) || request.examDate().isAfter(date(period, "end_date"))) {
            throw invalid("The examination date must fall within its selected academic year.");
        }
        List<Map<String, Object>> scopes = effectiveScopes(college, number(batch, "course_id"),
                number(batch, "curriculum_id"), request.batchId(), request.academicYearId(), request.examDate());
        if (scopes.size() != 1) {
            throw conflict(scopes.isEmpty() ? "RESULT_SCOPE_UNRESOLVED" : "RESULT_SCOPE_AMBIGUOUS",
                    "Exactly one effective authority scope must resolve for this examination.");
        }
        return create(EXAM_CONTEXT, college, params("authority_scope_id", scopes.getFirst().get("id"),
                "batch_id", request.batchId(), "curriculum_id", batch.get("curriculum_id"),
                "semester_id", request.semesterId(), "academic_year_id", request.academicYearId(),
                "session_code", code(request.sessionCode()), "kind", request.kind().name(),
                "exam_date", request.examDate()), request.evidence(), http);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> createRelease(long examId, PublicationRelease request, HttpServletRequest http) {
        long college = lock(false);
        Map<String, Object> exam = repository.require(EXAM_CONTEXT.table(), college, examId);
        if (request.publishedOn().isBefore(date(exam, "exam_date"))) {
            throw invalid("Publication cannot precede the examination.");
        }
        if (request.previousReleaseId() != null) {
            Map<String, Object> previous = repository.require(PUBLICATION_RELEASE.table(), college,
                    request.previousReleaseId());
            requireMatch(previous, "exam_context_id", examId);
            if (request.publishedOn().isBefore(date(previous, "published_on"))) {
                throw invalid("A subsequent publication cannot precede its referenced release.");
            }
        }
        return create(PUBLICATION_RELEASE, college, params("exam_context_id", examId,
                "previous_release_id", request.previousReleaseId(), "release_code", code(request.releaseCode()),
                "published_on", request.publishedOn(), "coverage_kind", request.coverageKind().name(),
                "declared_coverage", request.declaredCoverage().trim()), request.evidence(), http);
    }

    public ScopeResolution resolve(ScopeRequest request) {
        long college = tenant.requireEligibleCollegeForRead().getId();
        if (request.examContextId() == null) {
            if (request.courseId() == null || request.asOf() == null || request.enrollmentId() != null
                    || request.identifier() != null || request.namespace() != null || request.sourceAssignmentId() != null) {
                throw invalid("Provide Course and effective date, or an examination for historical resolution.");
            }
            checkAcademicScope(college, request.courseId(), request.curriculumId(), request.batchId(),
                    request.academicYearId());
            Long curriculum = effectiveCurriculum(college, request.curriculumId(), request.batchId());
            List<Map<String, Object>> scopes = effectiveScopes(college, request.courseId(), curriculum,
                    request.batchId(), request.academicYearId(), request.asOf());
            if (scopes.size() != 1) {
                return result(scopes.isEmpty() ? "AUTHORITY_UNRESOLVED" : "AUTHORITY_AMBIGUOUS", null, null,
                        null, null, List.of());
            }
            return result("RESOLVED", scopes.getFirst(), regulation(college, scopes.getFirst()), null, null, List.of());
        }
        Map<String, Object> exam = repository.require(EXAM_CONTEXT.table(), college, request.examContextId());
        Map<String, Object> scope = repository.require(AUTHORITY_SCOPE.table(), college,
                number(exam, "authority_scope_id"));
        Map<String, Object> regulation = regulation(college, scope);
        if (request.courseId() != null || request.curriculumId() != null || request.batchId() != null
                || request.academicYearId() != null || request.asOf() != null
                || (request.enrollmentId() != null && request.identifier() != null)
                || ((request.identifier() == null) != (request.namespace() == null))) {
            throw invalid("Examination supplies the academic scope. Use either enrollment or a typed identifier.");
        }
        Long enrollmentId = request.enrollmentId();
        if (request.identifier() != null) {
            if (request.identifier().isBlank() || request.namespace().isBlank()) {
                throw invalid("Both namespace and identifier must have a value.");
            }
            List<Map<String, Object>> matches = repository.query("""
                    SELECT DISTINCT x.enrollment_id FROM result_external_identifier x
                    JOIN student_enrollments e ON e.id=x.enrollment_id AND e.college_id=x.college_id
                    WHERE x.college_id=:c AND x.authority_id=:authority AND x.namespace=:namespace
                      AND x.normalized_value=:value AND (x.exam_context_id IS NULL OR x.exam_context_id=:exam)
                      AND e.batch_id=:batch AND e.lifecycle_status<>'DRAFT'
                    """ + EFFECTIVE + " LIMIT 2", params("c", college, "authority", regulation.get("authority_id"),
                    "namespace", code(request.namespace()), "value", request.identifier().strip(),
                    "exam", request.examContextId(), "batch", exam.get("batch_id"), "day", date(exam, "exam_date")));
            if (matches.size() != 1) {
                return result(matches.isEmpty() ? "IDENTIFIER_UNRESOLVED" : "IDENTIFIER_AMBIGUOUS", scope,
                        regulation, null, null, List.of());
            }
            enrollmentId = number(matches.getFirst(), "enrollment_id");
        }
        if (enrollmentId == null) {
            if (request.sourceAssignmentId() != null) {
                throw invalid("Select an enrollment before resolving a Subject.");
            }
            return result("RESOLVED", scope, regulation, null, null, List.of());
        }
        Map<String, Object> enrollment = enrollment(college, enrollmentId);
        requireMatch(enrollment, "batch_id", exam.get("batch_id"));
        requireMatch(enrollment, "curriculum_id", exam.get("curriculum_id"));
        LocalDate admitted = date(enrollment, "admission_date");
        if (admitted != null && date(exam, "exam_date").isBefore(admitted)) {
            return result("HISTORICAL_PLACEMENT_UNRESOLVED", scope, regulation, enrollmentId, null, List.of());
        }
        List<Map<String, Object>> placements = repository.query("""
                SELECT p.id, p.elective_selection_status FROM student_semester_enrollments p
                JOIN academic_years ay ON ay.id=p.academic_year_id AND ay.college_id=p.college_id
                 WHERE p.college_id=:c AND p.enrollment_id=:e AND p.semester_id=:semester
                   AND p.curriculum_id=:curriculum AND ay.start_date<=:day
                """, params("c", college, "e", enrollmentId, "semester", exam.get("semester_id"),
                "curriculum", exam.get("curriculum_id"), "day", date(exam, "exam_date")));
        if (placements.isEmpty()) {
            return result("HISTORICAL_PLACEMENT_UNRESOLVED", scope, regulation, enrollmentId, null, List.of());
        }
        long placement = number(placements.getFirst(), "id");
        List<Map<String, Object>> allocations = repository.query("""
                SELECT id, curriculum_subject_id, snapshot_subject_code, snapshot_subject_name, snapshot_unit_type,
                       snapshot_requirement_type, snapshot_credits, snapshot_max_marks, snapshot_passing_marks
                  FROM student_subject_allocations WHERE college_id=:c AND semester_enrollment_id=:p
                    AND status='ALLOCATED' ORDER BY id
                """, params("c", college, "p", placement));
        if (request.sourceAssignmentId() != null) {
            assignment(college, request.sourceAssignmentId(), number(scope, "course_id"));
            Long target = request.sourceAssignmentId();
            if (allocations.stream().noneMatch(row -> Objects.equals(row.get("curriculum_subject_id"),
                    request.sourceAssignmentId()))) {
                List<Map<String, Object>> equivalences = repository.query("""
                        SELECT target_assignment_id FROM result_subject_equivalence
                         WHERE college_id=:c AND authority_scope_id=:scope AND source_assignment_id=:source
                        """ + EFFECTIVE + " LIMIT 2", params("c", college, "scope", scope.get("id"),
                        "source", request.sourceAssignmentId(), "day", date(exam, "exam_date")));
                if (equivalences.size() != 1) {
                    return result("SUBJECT_UNRESOLVED", scope, regulation, enrollmentId, placement, List.of());
                }
                target = number(equivalences.getFirst(), "target_assignment_id");
            }
            Long selected = target;
            allocations = allocations.stream().filter(row -> selected.equals(row.get("curriculum_subject_id"))).toList();
        }
        String status = "RESOLVED";
        if (allocations.isEmpty()) {
            status = "SUBJECT_UNRESOLVED";
        } else if (request.sourceAssignmentId() == null
                && "PENDING_SELECTION".equals(placements.getFirst().get("elective_selection_status"))) {
            status = "HISTORICAL_ALLOCATION_INCOMPLETE";
        }
        return result(status, scope, regulation, enrollmentId, placement, allocations);
    }

    private Map<String, Object> assignment(long college, long id, long course) {
        Map<String, Object> assignment = repository.require("curriculum_subjects", college, id);
        requireMatch(publishedCurriculum(college, number(assignment, "curriculum_id")), "course_id", course);
        return assignment;
    }

    private Map<String, Object> publishedCurriculum(long college, long id) {
        Map<String, Object> curriculum = repository.require("curricula", college, id);
        if (!List.of("PUBLISHED", "ARCHIVED").contains(curriculum.get("status"))) {
            throw invalid("The Curriculum must represent a published version.");
        }
        return curriculum;
    }

    private Map<String, Object> enrollment(long college, long id) {
        Map<String, Object> enrollment = repository.require("student_enrollments", college, id);
        if ("DRAFT".equals(enrollment.get("lifecycle_status"))) {
            throw invalid("Use a finalized enrollment.");
        }
        return enrollment;
    }

    private Map<String, Object> regulation(long college, Map<String, Object> scope) {
        return repository.require(REGULATION.table(), college, number(scope, "regulation_id"));
    }

    private void checkAcademicScope(long college, long course, Long curriculum, Long batch, Long year) {
        repository.require("courses", college, course);
        if (curriculum != null) {
            requireMatch(publishedCurriculum(college, curriculum), "course_id", course);
        }
        if (batch != null) {
            Map<String, Object> owner = repository.require("course_batches", college, batch);
            requireMatch(owner, "course_id", course);
            if (curriculum != null) {
                requireMatch(owner, "curriculum_id", curriculum);
            }
        }
        if (year != null) {
            repository.require("academic_years", college, year);
        }
    }

    private List<Map<String, Object>> effectiveScopes(long college, long course, Long curriculum, Long batch,
                                                     Long year, LocalDate day) {
        return repository.query("SELECT * FROM result_authority_scope WHERE college_id=:c AND course_id=:course"
                + SCOPE_MATCH + EFFECTIVE + " ORDER BY id LIMIT 2", params("c", college, "course", course,
                "curriculum", curriculum, "batch", batch, "year", year, "day", day));
    }

    private Long effectiveCurriculum(long college, Long curriculum, Long batch) {
        return curriculum != null || batch == null ? curriculum
                : number(repository.require("course_batches", college, batch), "curriculum_id");
    }

    private ScopeResolution result(String status, Map<String, Object> scope, Map<String, Object> regulation,
                                   Long enrollment, Long placement, List<Map<String, Object>> allocations) {
        return new ScopeResolution(status, scope == null ? null : number(scope, "id"),
                regulation == null ? null : number(regulation, "authority_id"),
                regulation == null ? null : number(regulation, "id"), enrollment, placement,
                allocations.stream().map(ResultReferenceRepository::response).toList());
    }

    private void supersede(Resource resource, long college, Map<String, Object> old, LocalDate start, Long version) {
        if (version == null || !version.equals(number(old, "version"))) {
            throw conflict("RESULT_STALE_REFERENCE", "Reload the current reference before superseding it.");
        }
        LocalDate oldEnd = date(old, "valid_to");
        if (!start.isAfter(date(old, "valid_from")) || (oldEnd != null && start.isAfter(oldEnd))) {
            throw invalid("Supersession must start after the original start and within its effective window.");
        }
        if (repository.close(resource, college, number(old, "id"), start.minusDays(1), version) != 1) {
            throw conflict("RESULT_STALE_REFERENCE", "Reload the current reference before superseding it.");
        }
    }

    private void checkConflict(String sql, Map<String, Object> params, String error) {
        if (!repository.query(sql + " LIMIT 1", params).isEmpty()) {
            throw conflict(error, "An existing reference overlaps the requested scope and dates.");
        }
    }

    private long lock(boolean ownerOnly) {
        if (ownerOnly && security.requireCurrentPrincipal().getRole() != Role.COLLEGE_OWNER) {
            throw new AppException("ACCESS_DENIED", "Only the College Owner can maintain these references.",
                    HttpStatus.FORBIDDEN);
        }
        return tenant.requireLockedEligibleCollege().getId();
    }

    private Map<String, Object> create(Resource resource, long college, Map<String, Object> fields,
                                       String evidence, HttpServletRequest http) {
        fields.put("evidence", evidence.trim());
        Map<String, Object> saved;
        try {
            saved = repository.create(resource, college, fields);
        } catch (DuplicateKeyException ex) {
            throw conflict("RESULT_REFERENCE_DUPLICATE", "This reference or revision already exists.");
        }
        tenant.recordAudit(AuditEventType.RESULT_REFERENCE_CREATED, college, http,
                Map.of("resource", resource.name(), "referenceId", saved.get("id")));
        return response(saved);
    }

    private static void requireMatch(Map<String, Object> row, String key, Object expected) {
        if (!Objects.equals(row.get(key), expected)) {
            throw invalid("References do not belong to the same applicable academic scope.");
        }
    }

    private static void dateRange(LocalDate first, LocalDate last) {
        if (last != null && last.isBefore(first)) {
            throw invalid("The end date cannot precede the start date.");
        }
    }

    private static void checkNewVersion(Long expected) {
        if (expected != null) {
            throw invalid("An expected version requires a reference to supersede.");
        }
    }

    private static Long number(Map<String, Object> row, String key) {
        return ((Number) row.get(key)).longValue();
    }

    private static LocalDate date(Map<String, Object> row, String key) {
        Object value = row.get(key);
        return value instanceof Date date ? date.toLocalDate() : (LocalDate) value;
    }

    private static String code(String value) {
        String normalized = value.strip().toUpperCase(Locale.ROOT);
        if (normalized.isEmpty() || normalized.length() > 64) {
            throw invalid("Codes must contain between 1 and 64 characters after normalization.");
        }
        return normalized;
    }

    private static AppException invalid(String message) {
        return new AppException("RESULT_SCOPE_INVALID", message, HttpStatus.BAD_REQUEST);
    }

    private static AppException conflict(String code, String message) {
        return new AppException(code, message, HttpStatus.CONFLICT);
    }
}
