package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.*;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Configuration;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.DisplayPreference;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.MetricCode;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.ScopeRequest;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.ScopeResolution;
import com.acadlytic.modules.results.repository.ResultGovernanceRepository;
import com.acadlytic.modules.results.repository.ResultGovernanceRepository.*;
import com.acadlytic.modules.results.repository.ResultPolicyRepository;
import com.acadlytic.modules.results.repository.ResultReferenceRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class PolicyAssignmentService {
    private final ResultGovernanceRepository governance;
    private final ResultPolicyRepository policies;
    private final ResultReferenceRepository references;
    private final ResultReferenceService referenceService;
    private final AcademicTenantSupport tenant;

    public PolicyAssignmentService(ResultGovernanceRepository governance, ResultPolicyRepository policies,
                                   ResultReferenceRepository references, ResultReferenceService referenceService,
                                   AcademicTenantSupport tenant) {
        this.governance = governance;
        this.policies = policies;
        this.references = references;
        this.referenceService = referenceService;
        this.tenant = tenant;
    }

    record Effective(long policy, long activation, AssignmentKind kind, Assignment assignment) {}

    public Assignments list(int page, int size) {
        long college = tenant.requireEligibleCollegeForRead().getId();
        Instant now = now();
        Global pointer = governance.global(college);
        Activation global = governance.globalAt(college, now);
        Page<Course> courses = governance.courses(college, page, size);
        List<CourseAssignment> items = courses.items().stream()
                .map(course -> view(college, course, global, now)).toList();
        return new Assignments(pointer == null ? null : pointer.policy(),
                new Page<>(items, page, size, courses.totalElements()));
    }

    /**
     * Internal binding contract for the later staging service. Only a persisted binding should be
     * passed as established. Module 7.3 does not persist candidate bindings.
     */
    public Resolution resolveExam(long examContextId, PolicyBinding established) {
        long college = tenant.requireEligibleCollegeForRead().getId();
        Map<String, Object> exam = references.require("result_exam_context", college, examContextId);
        ScopeResolution scope = referenceService.resolve(new ScopeRequest(null, null, null, null, null,
                examContextId, null, null, null, null));
        if (!"RESOLVED".equals(scope.status()) || scope.authorityId() == null) {
            return new Resolution("AUTHORITY_UNRESOLVED", null);
        }
        long batch = ((Number) exam.get("batch_id")).longValue();
        long courseId = ((Number) references.require("course_batches", college, batch).get("course_id")).longValue();
        Course course = governance.course(college, courseId);
        long curriculum = ((Number) exam.get("curriculum_id")).longValue();
        long year = ((Number) exam.get("academic_year_id")).longValue();
        LocalDate examDate = localDate(exam.get("exam_date"));
        ScopeKey key = new ScopeKey(courseId, scope.authorityScopeId());
        List<AcademicScope> matching = examScopes(college, key, examDate, curriculum, batch, year);
        if (matching.size() != 1 || matching.getFirst().id() != key.authorityScopeId()) {
            return new Resolution(matching.size() > 1 ? "AUTHORITY_AMBIGUOUS" : "AUTHORITY_UNRESOLVED", null);
        }
        Instant endOfExamDate = examCutoff(examDate);
        Instant now = now();
        Instant knownAt = established == null ? now : established.resolvedAt();
        if (knownAt == null || knownAt.isAfter(now)
                || established != null && established.examContextId() != examContextId) {
            return new Resolution("HISTORICAL_BINDING_INVALID", null);
        }
        Instant at = knownAt.isBefore(endOfExamDate) ? knownAt : endOfExamDate;
        Effective effective = effective(college, course, key, governance.globalAt(college, at), at);
        boolean incompatible = effective != null && !applicable(policies.configuration(college, effective.policy()),
                scope.authorityId(), scope.regulationId());
        if ((effective == null || incompatible) && knownAt.isAfter(endOfExamDate)) {
            Assignment historical = governance.historicalAssignment(college, key, examDate, knownAt);
            if (historical != null && applicable(policies.configuration(college, historical.policy()),
                    scope.authorityId(), scope.regulationId())) {
                effective = fromAssignment(college, historical);
                incompatible = false;
                at = knownAt;
            }
        }
        if (effective == null || incompatible || established != null && !at.equals(knownAt)) {
            String status = incompatible ? "POLICY_INCOMPATIBLE" : "POLICY_UNCONFIGURED";
            return new Resolution(established == null ? status : "HISTORICAL_BINDING_INVALID", null);
        }
        PolicyBinding resolved = new PolicyBinding(examContextId, effective.policy(),
                effective.assignment() == null ? null : effective.assignment().id(), effective.activation(), at);
        if (established != null && !resolved.equals(established)) {
            return new Resolution("HISTORICAL_BINDING_INVALID", null);
        }
        return new Resolution("RESOLVED", resolved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CourseDisplay updateDisplay(long courseId, DisplayCommand command, HttpServletRequest http) {
        long college = tenant.requireLockedEligibleCollege().getId();
        Course course = governance.course(college, courseId);
        Instant now = now();
        Activation global = governance.globalAt(college, now);
        List<AcademicScope> scopes = governance.scopes(college, courseId, day(now));
        var validVersions = new LinkedHashSet<Long>();
        Effective broad = effective(college, course, global, now);
        if (broad != null && "COMPATIBLE".equals(compatibility(course, scopes,
                policies.configuration(college, broad.policy())))) {
            validVersions.add(broad.policy());
        }
        for (AcademicScope scope : scopes) {
            Effective scoped = effective(college, course, new ScopeKey(courseId, scope.id()), global, now);
            if (scoped != null && "COMPATIBLE".equals(scopedCompatibility(course, scopes, scope,
                    policies.configuration(college, scoped.policy())))) {
                validVersions.add(scoped.policy());
            }
        }
        if (validVersions.isEmpty()) {
            throw conflict("RESULT_DISPLAY_POLICY_REQUIRED", "An effective policy is required for Course display preferences.");
        }
        List<Configuration> configs = validVersions.stream().map(id -> policies.configuration(college, id)).toList();
        Set<MetricCode> seen = new HashSet<>();
        for (DisplayPreference preference : command.preferences()) {
            if (!seen.add(preference.metricCode()) || configs.stream().noneMatch(
                    config -> numericPreference(config, preference.metricCode()))) {
                throw new AppException("RESULT_DISPLAY_METRIC_INVALID",
                        "Use distinct numerical metrics from the applicable policy.", HttpStatus.BAD_REQUEST);
            }
        }
        CourseDisplay previous = governance.display(college, courseId);
        if (!Objects.equals(previous.version(), command.expectedVersion())
                || !governance.saveDisplay(college, courseId, command.expectedVersion(), command.preferences())) {
            throw conflict("RESULT_DISPLAY_STALE", "Reload Course display preferences before editing.");
        }
        CourseDisplay saved = governance.display(college, courseId);
        tenant.recordAudit(AuditEventType.RESULT_COURSE_DISPLAY_UPDATED, college, http,
                Map.of("courseId", courseId, "policyVersionIds", validVersions, "displayVersion", saved.version()));
        return saved;
    }

    Effective effective(long college, Course course, Activation global, Instant at) {
        return effective(college, course, new ScopeKey(course.id(), null), global, at);
    }

    Effective effective(long college, Course course, ScopeKey key, Activation global, Instant at) {
        Assignment assignment = governance.assignment(college, key, at);
        if (assignment == null && key.authorityScopeId() != null) {
            assignment = governance.assignment(college, new ScopeKey(course.id(), null), at);
        }
        if (assignment != null) return fromAssignment(college, assignment);
        // A Course missing from the last reviewed inventory was created after that review.
        if (global == null || course.createdAt().isAfter(at) || global.inventory().contains(course.id())) {
            return null;
        }
        return requireSealed(college, new Effective(global.policy(), global.id(), AssignmentKind.INHERITED, null));
    }

    private Effective fromAssignment(long college, Assignment assignment) {
        return requireSealed(college, new Effective(assignment.policy(), assignment.activation(),
                assignment.kind(), assignment));
    }

    private Effective requireSealed(long college, Effective effective) {
        if (!"SEALED".equals(policies.version(college, effective.policy()).state())) {
            throw conflict("RESULT_POLICY_INTEGRITY", "An effective assignment must refer to a sealed policy.");
        }
        return effective;
    }

    private CourseAssignment view(long college, Course course, Activation global, Instant now) {
        Effective effective = effective(college, course, global, now);
        CourseDisplay stored = governance.display(college, course.id());
        List<AcademicScope> scopes = governance.scopes(college, course.id(), day(now));
        List<ScopedAssignment> scopeViews = scopes.stream().map(scope -> {
            Effective scoped = effective(college, course, new ScopeKey(course.id(), scope.id()), global, now);
            String status = scoped == null ? "POLICY_UNCONFIGURED" : scopedCompatibility(course, scopes, scope,
                    policies.configuration(college, scoped.policy()));
            List<DisplayPreference> display = "COMPATIBLE".equals(status)
                    ? mergedDisplay(college, scoped.policy(), stored) : List.of();
            return new ScopedAssignment(scope.id(), scope.authority(), scope.regulation(), scope.curriculum(),
                    scope.batch(), scope.year(), status, scoped == null ? null : scoped.kind(),
                    scoped == null ? null : scoped.policy(), display);
        }).toList();
        if (effective == null) {
            return new CourseAssignment(course.id(), course.code(), course.name(), "POLICY_UNCONFIGURED", null, null,
                    new CourseDisplay(course.id(), stored.version(), List.of()), scopeViews);
        }
        Configuration config = policies.configuration(college, effective.policy());
        List<AcademicScope> fallbackScopes = scopes.stream().filter(scope ->
                governance.assignment(college, new ScopeKey(course.id(), scope.id()), now) == null).toList();
        String applicability = compatibility(course, fallbackScopes, config);
        List<DisplayPreference> display = "COMPATIBLE".equals(applicability)
                ? mergedDisplay(college, effective.policy(), stored) : List.of();
        return new CourseAssignment(course.id(), course.code(), course.name(), applicability, effective.kind(),
                effective.policy(), new CourseDisplay(course.id(), stored.version(), display), scopeViews);
    }

    private List<DisplayPreference> mergedDisplay(long college, long policy, CourseDisplay stored) {
        Configuration config = policies.configuration(college, policy);
        Map<MetricCode, DisplayPreference> merged = new EnumMap<>(MetricCode.class);
        policies.display(college, policy).forEach(preference -> merged.put(preference.metricCode(), preference));
        stored.preferences().stream().filter(preference -> numericPreference(config, preference.metricCode()))
                .forEach(preference -> merged.put(preference.metricCode(), preference));
        return List.copyOf(merged.values());
    }

    static String compatibility(Course course, List<AcademicScope> scopes, Configuration configuration) {
        if (!"ACTIVE".equals(course.status()) || scopes.isEmpty() || scopes.stream().anyMatch(scope -> !scope.published())) {
            return "ACADEMIC_SCOPE_UNRESOLVED";
        }
        for (int first = 0; first < scopes.size(); first++) {
            for (int second = first + 1; second < scopes.size(); second++) {
                AcademicScope a = scopes.get(first);
                AcademicScope b = scopes.get(second);
                if (overlaps(a, b)) {
                    return "ACADEMIC_SCOPE_AMBIGUOUS";
                }
            }
        }
        return scopes.stream().allMatch(scope -> applicable(configuration, scope.authority(), scope.regulation()))
                ? "COMPATIBLE" : "POLICY_INCOMPATIBLE";
    }

    static String scopedCompatibility(Course course, List<AcademicScope> scopes, AcademicScope scope,
                                      Configuration configuration) {
        if (!"ACTIVE".equals(course.status()) || !scope.published() || !scopes.contains(scope)) {
            return "ACADEMIC_SCOPE_UNRESOLVED";
        }
        if (scopes.stream().anyMatch(other -> scope.id() != other.id() && overlaps(scope, other))) {
            return "ACADEMIC_SCOPE_AMBIGUOUS";
        }
        return applicable(configuration, scope.authority(), scope.regulation()) ? "COMPATIBLE" : "POLICY_INCOMPATIBLE";
    }

    List<AcademicScope> examScopes(long college, ScopeKey key, LocalDate day, long curriculum, long batch, long year) {
        return governance.scopes(college, key.courseId(), day).stream().filter(scope -> !scope.from().isAfter(day)
                && intersects(scope.curriculum(), curriculum) && intersects(scope.batch(), batch)
                && intersects(scope.year(), year)).toList();
    }

    static Instant examCutoff(LocalDate date) {
        return date.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC).minus(1, ChronoUnit.MICROS);
    }

    private static boolean overlaps(AcademicScope a, AcademicScope b) {
        return intersects(a.curriculum(), b.curriculum()) && intersects(a.batch(), b.batch())
                && intersects(a.year(), b.year()) && (a.to() == null || !a.to().isBefore(b.from()))
                && (b.to() == null || !b.to().isBefore(a.from()));
    }

    private static boolean intersects(Long left, Long right) {
        return left == null || right == null || left.equals(right);
    }

    static boolean applicable(Configuration configuration, long authority, long regulation) {
        return (configuration.authorityId() == null || configuration.authorityId() == authority)
                && (configuration.regulationId() == null || configuration.regulationId() == regulation);
    }

    private static boolean numericPreference(Configuration configuration, MetricCode code) {
        return code != MetricCode.GRADE && code != MetricCode.ACADEMIC_OUTCOME && code != MetricCode.EXCEPTIONAL_STATUS
                && configuration.metrics().stream().anyMatch(metric -> metric.code() == code);
    }

    static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    static LocalDate day(Instant instant) {
        return instant.atZone(ZoneOffset.UTC).toLocalDate();
    }

    private static LocalDate localDate(Object date) {
        return date instanceof Date sqlDate ? sqlDate.toLocalDate() : (LocalDate) date;
    }

    static AppException conflict(String code, String message) {
        return new AppException(code, message, HttpStatus.CONFLICT);
    }
}
