package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.*;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Configuration;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Disposition;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.EvidenceStatus;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Validation;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Version;
import com.acadlytic.modules.results.repository.ResultGovernanceRepository;
import com.acadlytic.modules.results.repository.ResultGovernanceRepository.*;
import com.acadlytic.modules.results.repository.ResultPolicyRepository;
import com.acadlytic.modules.results.service.PolicyAssignmentService.Effective;
import com.acadlytic.security.SecurityContextService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

import static com.acadlytic.modules.results.service.PolicyAssignmentService.conflict;
import static com.acadlytic.modules.results.service.PolicyAssignmentService.day;
import static com.acadlytic.modules.results.service.PolicyAssignmentService.now;

@Service
@Transactional(readOnly = true)
public class ResultPolicyImpactService {
    private static final String UNAVAILABLE = "NOT_IMPLEMENTED";
    private static final long PREVIEW_MINUTES = 15;

    private final ResultGovernanceRepository governance;
    private final ResultPolicyRepository policies;
    private final PolicyAssignmentService assignments;
    private final PolicyRuleValidator validator;
    private final AcademicTenantSupport tenant;
    private final SecurityContextService security;
    private final ObjectMapper json;

    public ResultPolicyImpactService(ResultGovernanceRepository governance, ResultPolicyRepository policies,
                                     PolicyAssignmentService assignments, PolicyRuleValidator validator,
                                     AcademicTenantSupport tenant, SecurityContextService security, ObjectMapper json) {
        this.governance = governance;
        this.policies = policies;
        this.assignments = assignments;
        this.validator = validator;
        this.tenant = tenant;
        this.security = security;
        this.json = json;
    }

    private record CourseFence(ScopeKey key, Course course, List<AcademicScope> scopes, Effective previous) {}
    private record ReviewState(Version target, Global global, ImpactReview review, List<CourseFence> fences,
                               List<Long> inventory, String dependencyDigest) {}

    public Comparison compare(Long before, long after) {
        long college = tenant.requireEligibleCollegeForRead().getId();
        return compare(college, before, after, new HashMap<>());
    }

    public Page<Audit> audit(int page, int size) {
        return governance.audit(tenant.requireEligibleCollegeForRead().getId(), page, size);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Preview preview(ImpactCommand raw, HttpServletRequest http) {
        long college = tenant.requireLockedEligibleCollege().getId();
        ImpactCommand command = normalize(raw);
        Instant at = now();
        ReviewState state = review(college, command, at);
        Instant expires = at.plus(PREVIEW_MINUTES, ChronoUnit.MINUTES);
        String confirmation = digest(List.of(college, command, state.target(), state.dependencyDigest(),
                state.review(), at.toString(), expires.toString()));
        long id = governance.saveImpact(college, state.target().id(), command, state.review(), state.dependencyDigest(),
                confirmation, at, expires);
        tenant.recordAudit(AuditEventType.RESULT_POLICY_IMPACT_PREVIEWED, college, http,
                Map.of("impactId", id, "policyVersionId", state.target().id(), "operation", command.operation().name(),
                        "selectedCount", command.selections().size(), "expiresAt", expires.toString()));
        return new Preview(id, command, state.target().id(), state.review(), expires, confirmation);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Receipt activate(ActivationCommand command, HttpServletRequest http) {
        var actor = security.requireCurrentPrincipal();
        if (actor.getRole() != Role.COLLEGE_OWNER) {
            throw new AppException("ACCESS_DENIED", "Only the College Owner may activate or restore a policy.",
                    HttpStatus.FORBIDDEN);
        }
        long college = tenant.requireLockedEligibleCollege().getId();
        if (!command.confirmed()) {
            throw invalid("Explicit confirmation of the reviewed impact is required.");
        }
        String requestDigest = digest(List.of(actor.getUserId(), command));
        Activation replay = governance.replay(college, command.idempotencyKey());
        if (replay != null) {
            if (!replay.requestDigest().equals(requestDigest)) {
                throw conflict("RESULT_ACTIVATION_KEY_CONFLICT", "The idempotency key already identifies a different request.");
            }
            return receipt(college, replay);
        }

        Impact preview = governance.impact(college, command.impactId());
        Instant at = now();
        if (!at.isBefore(preview.expires()) || !preview.confirmation().equals(command.confirmationDigest())
                || !Objects.equals(preview.command().expectedVersion(), command.expectedVersion())) {
            throw stale();
        }
        ReviewState current;
        try {
            current = review(college, preview.command(), at);
        } catch (AppException ex) {
            if (ex.getStatus() == HttpStatus.NOT_FOUND || "RESULT_ASSIGNMENT_AMBIGUOUS".equals(ex.getErrorCode())) {
                throw stale();
            }
            throw ex;
        }
        if (current.target().id() != preview.target() || !current.dependencyDigest().equals(preview.dependencies())) {
            throw stale();
        }
        if (current.review().selectedEligibleScopes() != preview.command().selections().size()) {
            throw conflict("RESULT_POLICY_SELECTION_INELIGIBLE",
                    "Some selected Courses are incompatible, unresolved or missing explicit custom replacement.");
        }
        Instant effectiveAt = now();
        if (!effectiveAt.isBefore(preview.expires()) || !day(effectiveAt).equals(day(at))) {
            throw stale();
        }
        // Assignments use half-open intervals. Even repeated same-clock writes have a strictly later start.
        for (CourseFence fence : current.fences()) {
            Assignment previous = fence.previous() == null ? null : fence.previous().assignment();
            if (previous != null && !effectiveAt.isAfter(previous.from())) {
                throw stale();
            }
        }
        if (preview.command().operation() != Operation.RESTORE_INHERITANCE
                && !governance.seal(college, preview.target(), current.target().version())) {
            throw stale();
        }

        long activationId;
        try {
            activationId = governance.activate(college, preview, command, actor.getUserId(), requestDigest,
                    effectiveAt, current.inventory());
        } catch (DuplicateKeyException ex) {
            throw conflict("RESULT_ACTIVATION_ALREADY_RECORDED", "This impact preview already has an activation receipt.");
        }
        Map<ScopeKey, Effective> before = new HashMap<>();
        current.fences().forEach(fence -> before.put(fence.key(), fence.previous()));
        for (CourseDecision decision : current.review().courses()) {
            writeAssignment(college, activationId, decision, before.get(decision.key()),
                    preview.command(), effectiveAt);
        }
        if (preview.command().operation() == Operation.GLOBAL
                && !governance.setGlobal(college, preview.target(), activationId, current.global())) {
            throw stale();
        }
        for (CourseDecision decision : current.review().courses()) {
            if (current.review().deferredScopes().contains(decision.key())) {
                governance.defer(college, activationId, decision.key(), decision.beforeVersionId(),
                        decision.afterVersionId());
            }
        }
        Map<String, Object> audit = new LinkedHashMap<>();
        audit.put("activationId", activationId);
        audit.put("impactId", preview.id());
        audit.put("operation", preview.command().operation().name());
        audit.put("reason", command.reason().strip());
        audit.put("beforeVersionId", current.review().comparison().beforeVersionId());
        audit.put("afterVersionId", preview.target());
        audit.put("selectedCourseIds", preview.command().selections().stream().map(Selection::courseId).toList());
        audit.put("selectedScopes", preview.command().selections().stream().map(Selection::key).toList());
        if (preview.command().historicalApplicability() != null) {
            audit.put("academicFrom", preview.command().historicalApplicability().academicFrom().toString());
            audit.put("academicTo", preview.command().historicalApplicability().academicTo().toString());
        }
        audit.put("retainedCourseCount", current.review().retainedCourses());
        audit.put("deferredCourseCount", current.review().deferredCourseIds().size());
        tenant.recordAudit(AuditEventType.RESULT_POLICY_ACTIVATED, college, http, audit);
        return new Receipt(activationId, preview.id(), preview.target(), preview.command().operation(), effectiveAt,
                current.review().deferredCourseIds(), affected(current.review()), preview.command().historicalApplicability());
    }

    private void writeAssignment(long college, long activation, CourseDecision decision, Effective previous,
                                 ImpactCommand command, Instant at) {
        AssignmentKind kind = switch (decision.decision()) {
            case RETAIN -> AssignmentKind.RETAINED;
            case RESTORE -> AssignmentKind.INHERITED;
            case APPLY, REPLACE_CUSTOM ->
                    command.operation() == Operation.GLOBAL ? AssignmentKind.INHERITED : AssignmentKind.CUSTOM;
            default -> null;
        };
        if (kind == null) {
            return;
        }
        if (previous != null && previous.assignment() != null
                && Objects.equals(previous.assignment().scopeId(), decision.authorityScopeId())
                && !governance.close(college, previous.assignment(), at)) {
            throw stale();
        }
        governance.assign(college, decision.key(), decision.afterVersionId(), activation, kind, at,
                command.historicalApplicability());
    }

    private Receipt receipt(long college, Activation activation) {
        Impact impact = governance.impact(college, activation.impact());
        return new Receipt(activation.id(), activation.impact(), activation.policy(), activation.operation(),
                activation.effectiveAt(), governance.deferred(college, activation.id()), affected(impact.review()),
                impact.command().historicalApplicability());
    }

    private static List<CourseDecision> affected(ImpactReview review) {
        return review.courses().stream().filter(course -> switch (course.decision()) {
            case APPLY, REPLACE_CUSTOM, RESTORE, RETAIN -> true;
            default -> false;
        }).toList();
    }

    private ReviewState review(long college, ImpactCommand command, Instant at) {
        Global global = governance.global(college);
        Activation effectiveGlobal = governance.globalAt(college, at);
        if ((global == null) != (effectiveGlobal == null)
                || global != null && (global.activation() != effectiveGlobal.id() || global.policy() != effectiveGlobal.policy())) {
            throw conflict("RESULT_GLOBAL_INTEGRITY", "Global policy pointer and activation history disagree.");
        }

        Version target = target(college, command, global);
        Map<Long, Configuration> configs = new HashMap<>();
        Configuration proposed = config(college, target.id(), configs);
        Validation validation = validator.validate(proposed, List.of());
        if (validation.disposition() != Disposition.SUPPORTED || !validation.configurationComplete()) {
            throw conflict("RESULT_POLICY_NOT_READY", "Complete supported draft configuration before governance review.");
        }
        if (command.operation() == Operation.HISTORICAL) {
            return reviewHistorical(college, command, target, global, proposed, at);
        }

        List<Course> reviewed = command.operation() == Operation.GLOBAL ? governance.allCourses(college)
                : List.of(governance.course(college, command.selections().getFirst().courseId()));
        Map<ScopeKey, Selection> selections = new HashMap<>();
        for (Selection item : command.selections()) {
            governance.course(college, item.courseId());
            if (item.authorityScopeId() != null) governance.scope(college, item.key());
            selections.put(item.key(), item);
        }
        List<CourseFence> fences = new ArrayList<>();
        List<CourseDecision> decisions = new ArrayList<>();
        Map<Long, Comparison> scopedComparisons = new LinkedHashMap<>();
        TreeSet<Long> students = new TreeSet<>();
        TreeSet<Long> enrollments = new TreeSet<>();
        List<ScopeKey> deferred = new ArrayList<>();
        Set<Long> applicable = new HashSet<>();
        Set<Long> selectedCourses = new HashSet<>();
        Set<Long> incompatible = new HashSet<>();
        Set<Long> retained = new HashSet<>();
        Set<Long> preservedCustom = new HashSet<>();
        Set<Long> replaced = new HashSet<>();
        int selectedScopes = 0;
        LocalDate day = day(at);

        for (Course course : reviewed) {
            List<AcademicScope> scopes = governance.scopes(college, course.id(), day);
            ScopeKey broad = new ScopeKey(course.id(), null);
            Map<Long, AcademicScope> byId = new LinkedHashMap<>();
            Set<Long> explicit = new HashSet<>();
            for (AcademicScope scope : scopes) {
                byId.put(scope.id(), scope);
                if (governance.assignment(college, new ScopeKey(course.id(), scope.id()), at) != null) {
                    explicit.add(scope.id());
                }
            }
            List<AcademicScope> fallback = scopes.stream().filter(scope -> !explicit.contains(scope.id())).toList();
            Effective priorBroad = relevantPrevious(college, course, broad, effectiveGlobal, at, scopes, fallback,
                    null, configs);
            Set<ScopeKey> keys = new java.util.LinkedHashSet<>();
            if (command.operation() == Operation.GLOBAL) {
                keys.add(broad);
                for (AcademicScope scope : scopes) {
                    ScopeKey scoped = new ScopeKey(course.id(), scope.id());
                    if (explicit.contains(scope.id()) || priorBroad == null && effectiveGlobal != null
                            && !selections.containsKey(broad)) {
                        keys.add(scoped);
                    }
                }
            }
            command.selections().stream().filter(item -> item.courseId() == course.id())
                    .map(Selection::key).forEach(keys::add);

            for (ScopeKey key : keys) {
                AcademicScope scope = key.authorityScopeId() == null ? null : byId.get(key.authorityScopeId());
                List<AcademicScope> coverage = key.authorityScopeId() == null ? fallback
                        : scope == null ? List.of() : List.of(scope);
                Effective previous = key.authorityScopeId() == null ? priorBroad
                        : relevantPrevious(college, course, key, effectiveGlobal, at, scopes, coverage, scope, configs);
                fences.add(new CourseFence(key, course, scopes, previous));
                String applicability = applicability(course, key, scopes, coverage, scope, proposed);
                boolean compatible = "COMPATIBLE".equals(applicability);
                if (compatible) applicable.add(course.id());
                else incompatible.add(course.id());
                Selection chosen = selections.get(key);
                Decision decision = decision(command.operation(), chosen, previous, compatible);
                // Absent narrower assignments use their Course fallback. An existing narrower
                // assignment is always considered separately, even during a Course-wide update.
                Long before = previous == null ? null : previous.policy();
                Long after = switch (decision) {
                    case APPLY, REPLACE_CUSTOM, RESTORE -> target.id();
                    default -> before;
                };
                AssignmentKind priorKind = previous == null ? null : previous.kind();
                decisions.add(new CourseDecision(course.id(), key.authorityScopeId(), decision, before, after,
                        priorKind, applicability));
                if (decision == Decision.RETAIN || decision == Decision.PRESERVE && priorKind == AssignmentKind.RETAINED) {
                    retained.add(course.id());
                }
                if (decision == Decision.PRESERVE && priorKind == AssignmentKind.CUSTOM) {
                    preservedCustom.add(course.id());
                }
                if (decision == Decision.APPLY || decision == Decision.REPLACE_CUSTOM || decision == Decision.RESTORE) {
                    selectedScopes++;
                    selectedCourses.add(course.id());
                    if (priorKind == AssignmentKind.CUSTOM) replaced.add(course.id());
                    for (AcademicScope included : coverage) {
                        collectEnrollmentEvidence(college, course.id(), included, students, enrollments);
                    }
                    if (before != null) {
                        Comparison difference = scopedComparisons.computeIfAbsent(before,
                                id -> compare(college, id, target.id(), configs));
                        if (!before.equals(after) && !difference.differences().isEmpty()) deferred.add(key);
                    }
                }
            }
        }
        Long comparisonBefore = command.operation() == Operation.GLOBAL
                ? (global == null ? null : global.policy()) : decisions.getFirst().beforeVersionId();
        ImpactReview review = new ImpactReview(compare(college, comparisonBefore, target.id(), configs),
                List.copyOf(scopedComparisons.values()), List.copyOf(decisions), applicable.size(), selectedCourses.size(),
                selectedScopes, retained.size(), preservedCustom.size(), replaced.size(), incompatible.size(),
                students.size(), enrollments.size(), deferred.stream().map(ScopeKey::courseId).distinct().toList(),
                List.copyOf(deferred), UNAVAILABLE, UNAVAILABLE, UNAVAILABLE);
        List<Long> inventory = command.operation() == Operation.GLOBAL ? reviewed.stream().map(Course::id).toList() : List.of();
        Object pointerFence = command.operation() == Operation.CUSTOM ? "COURSE_SPECIFIC" : Objects.toString(global);
        String dependencies = digest(List.of(college, command, target, pointerFence, fences, review, students, enrollments));
        return new ReviewState(target, global, review, fences, inventory, dependencies);
    }

    private Effective relevantPrevious(long college, Course course, ScopeKey key, Activation active, Instant at,
                                       List<AcademicScope> scopes, List<AcademicScope> coverage, AcademicScope scope,
                                       Map<Long, Configuration> configs) {
        Effective previous = assignments.effective(college, course, key, active, at);
        if (previous != null && previous.assignment() == null && !"COMPATIBLE".equals(
                applicability(course, key, scopes, coverage, scope, config(college, previous.policy(), configs)))) {
            return null;
        }
        return previous;
    }

    private static String applicability(Course course, ScopeKey key, List<AcademicScope> all,
                                        List<AcademicScope> coverage, AcademicScope exact, Configuration proposed) {
        if (key.authorityScopeId() != null) {
            return exact == null ? "ACADEMIC_SCOPE_UNRESOLVED"
                    : PolicyAssignmentService.scopedCompatibility(course, all, exact, proposed);
        }
        if (coverage.stream().anyMatch(scope -> "ACADEMIC_SCOPE_AMBIGUOUS".equals(
                PolicyAssignmentService.scopedCompatibility(course, all, scope, proposed)))) {
            return "ACADEMIC_SCOPE_AMBIGUOUS";
        }
        return PolicyAssignmentService.compatibility(course, coverage, proposed);
    }

    private ReviewState reviewHistorical(long college, ImpactCommand command, Version target, Global global,
                                         Configuration proposed, Instant at) {
        ScopeKey key = command.selections().getFirst().key();
        HistoricalApplicability period = command.historicalApplicability();
        Course course = governance.course(college, key.courseId());
        AcademicScope scope = governance.scope(college, key);
        if (period.evidenceStatus() != EvidenceStatus.VERIFIED || period.evidence().isBlank()
                || period.academicFrom().isBefore(scope.from()) || period.academicTo().isBefore(period.academicFrom())
                || !period.academicTo().isBefore(day(at))
                || scope.to() != null && period.academicTo().isAfter(scope.to())
                || !scope.published() || !Objects.equals(proposed.authorityId(), scope.authority())
                || !Objects.equals(proposed.regulationId(), scope.regulation())) {
            throw conflict("RESULT_HISTORICAL_APPLICABILITY_UNSUPPORTED",
                    "Supply verified evidence, exact authority and regulation, and past dates within the authorized scope.");
        }
        if (governance.historicalOverlap(college, key, period)) {
            throw conflict("RESULT_HISTORICAL_REVISION_REQUIRED",
                    "Historical coverage already exists. Use an authorized revision workflow to amend it.");
        }
        List<HistoricalExam> exams = governance.historicalExams(college, scope.id(), period);
        if (exams.isEmpty()) {
            throw conflict("RESULT_HISTORICAL_EXAM_REQUIRED", "Record a verified historical examination before reviewing applicability.");
        }
        TreeSet<Long> students = new TreeSet<>();
        TreeSet<Long> enrollments = new TreeSet<>();
        List<List<AcademicScope>> examScopes = new ArrayList<>();
        for (HistoricalExam exam : exams) {
            List<AcademicScope> matching = assignments.examScopes(college, key, exam.date(), exam.curriculum(),
                    exam.batch(), exam.year());
            if (matching.size() != 1 || matching.getFirst().id() != scope.id()) {
                throw conflict("RESULT_HISTORICAL_APPLICABILITY_UNSUPPORTED", "Historical examination scope is unresolved or ambiguous.");
            }
            examScopes.add(matching);
            Instant cutoff = PolicyAssignmentService.examCutoff(exam.date());
            Effective existing = assignments.effective(college, course, key, governance.globalAt(college, cutoff), cutoff);
            if (existing != null && PolicyAssignmentService.applicable(policies.configuration(college, existing.policy()),
                    scope.authority(), scope.regulation())) {
                throw conflict("RESULT_HISTORICAL_REVISION_REQUIRED",
                        "An examination already has applicable policy history. Historical governance cannot replace it.");
            }
            AcademicScope exactExam = new AcademicScope(scope.id(), scope.authority(), scope.regulation(),
                    exam.curriculum(), exam.batch(), exam.year(), scope.from(), scope.to(), scope.version(), true);
            collectEnrollmentEvidence(college, course.id(), exactExam, students, enrollments);
        }
        CourseDecision decision = new CourseDecision(course.id(), scope.id(), Decision.APPLY, null, target.id(),
                null, "HISTORICAL_COMPATIBLE");
        ImpactReview review = new ImpactReview(compare(college, null, target.id(), new HashMap<>()), List.of(),
                List.of(decision), 1, 1, 1, 0, 0, 0, 0, students.size(), enrollments.size(), List.of(), List.of(),
                UNAVAILABLE, UNAVAILABLE, UNAVAILABLE);
        List<CourseFence> fences = List.of(new CourseFence(key, course, List.of(scope), null));
        String dependencies = digest(List.of(college, command, target, fences, exams, examScopes, review, students, enrollments));
        return new ReviewState(target, global, review, fences, List.of(), dependencies);
    }

    private void collectEnrollmentEvidence(long college, long course, AcademicScope scope,
                                           Set<Long> students, Set<Long> enrollments) {
        governance.enrollmentEvidence(college, course, scope).forEach(evidence -> {
            students.add(evidence.student());
            enrollments.add(evidence.enrollment());
        });
    }

    private Version target(long college, ImpactCommand command, Global global) {
        if (command.operation() == Operation.RESTORE_INHERITANCE) {
            if (global == null) {
                throw conflict("RESULT_GLOBAL_NOT_CONFIGURED", "Activate a compatible Global Default before restoring inheritance.");
            }
            Version current = policies.version(college, global.policy());
            if (!"SEALED".equals(current.state())) {
                throw conflict("RESULT_POLICY_INTEGRITY", "The Global Default must refer to a sealed policy.");
            }
            return current;
        }
        Version version = policies.version(college, command.draftId());
        if (!"DRAFT".equals(version.state()) || version.version() != command.expectedVersion()) {
            throw stale();
        }
        return version;
    }

    private static Decision decision(Operation operation, Selection selected, Effective previous, boolean compatible) {
        if (selected == null) {
            if (previous == null) return Decision.UNCONFIGURED;
            return previous.kind() == AssignmentKind.INHERITED ? Decision.RETAIN : Decision.PRESERVE;
        }
        if (!compatible) return Decision.INCOMPATIBLE;
        boolean custom = previous != null && previous.kind() == AssignmentKind.CUSTOM;
        if (custom && !selected.replaceCustom()) return Decision.PRESERVE;
        if (selected.replaceCustom() && !custom) return Decision.INCOMPATIBLE;
        if (operation == Operation.RESTORE_INHERITANCE) {
            return previous == null || previous.kind() == AssignmentKind.INHERITED ? Decision.INCOMPATIBLE : Decision.RESTORE;
        }
        return custom ? Decision.REPLACE_CUSTOM : Decision.APPLY;
    }

    private ImpactCommand normalize(ImpactCommand command) {
        List<Selection> ordered = command.selections().stream().sorted(Comparator.comparing(Selection::courseId)
                .thenComparing(Selection::authorityScopeId, Comparator.nullsFirst(Comparator.naturalOrder()))).toList();
        if (ordered.stream().map(Selection::key).distinct().count() != ordered.size()
                || command.operation() != Operation.GLOBAL && ordered.size() != 1) {
            throw invalid("Select unique academic scopes and exactly one scope for a Course-specific action.");
        }
        Set<Long> broad = new HashSet<>();
        ordered.stream().filter(item -> item.authorityScopeId() == null).forEach(item -> broad.add(item.courseId()));
        if (ordered.stream().anyMatch(item -> item.authorityScopeId() != null && broad.contains(item.courseId()))) {
            throw invalid("Select the Course-wide fallback or exact scopes for a Course in one activation.");
        }
        boolean restoration = command.operation() == Operation.RESTORE_INHERITANCE;
        if (restoration ? command.draftId() != null || command.expectedVersion() != null
                : command.draftId() == null || command.expectedVersion() == null) {
            throw invalid("Material changes require a draft and expected version. Restore uses the reviewed Global version.");
        }
        if (command.operation() == Operation.HISTORICAL) {
            Selection scope = ordered.getFirst();
            if (scope.authorityScopeId() == null || scope.replaceCustom() || command.historicalApplicability() == null) {
                throw invalid("Historical configuration requires an exact academic scope and evidence-backed academic dates.");
            }
        } else if (command.historicalApplicability() != null) {
            throw invalid("Historical academic dates require a historical configuration operation.");
        }
        return new ImpactCommand(command.operation(), command.draftId(), command.expectedVersion(), ordered,
                command.historicalApplicability());
    }

    private Configuration config(long college, long id, Map<Long, Configuration> cached) {
        return cached.computeIfAbsent(id, version -> {
            policies.version(college, version);
            return policies.configuration(college, version);
        });
    }

    private Comparison compare(long college, Long before, long after, Map<Long, Configuration> cached) {
        ObjectNode prior = before == null ? json.createObjectNode() : semantic(config(college, before, cached));
        ObjectNode next = semantic(config(college, after, cached));
        TreeSet<String> names = new TreeSet<>();
        prior.fieldNames().forEachRemaining(names::add);
        next.fieldNames().forEachRemaining(names::add);
        List<Difference> differences = new ArrayList<>();
        for (String name : names) {
            JsonNode left = prior.path(name).isMissingNode() ? NullNode.instance : prior.path(name);
            JsonNode right = next.path(name).isMissingNode() ? NullNode.instance : next.path(name);
            if (!left.equals(right)) differences.add(new Difference(name, left, right));
        }
        return new Comparison(before, after, List.copyOf(differences));
    }

    private ObjectNode semantic(Configuration configuration) {
        ObjectNode node = json.valueToTree(configuration);
        node.remove("sourceEvidence");
        Map.of("components", "code", "gradeBands", "code", "gradeAliases", "code", "metrics", "code",
                "rules", "output", "exceptionalStatuses", "code").forEach((field, key) -> {
            if (node.path(field).isArray()) {
                List<JsonNode> values = new ArrayList<>();
                node.get(field).forEach(values::add);
                values.sort(Comparator.comparing(value -> value.path(key).asText()));
                ArrayNode ordered = json.createArrayNode();
                values.forEach(ordered::add);
                node.set(field, ordered);
            }
        });
        return node;
    }

    private String digest(Object value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(governance.encode(value).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable.", ex);
        }
    }

    private static AppException stale() {
        return conflict("RESULT_POLICY_IMPACT_STALE", "Generate and review a new policy impact preview.");
    }

    private static AppException invalid(String message) {
        return new AppException("RESULT_GOVERNANCE_INVALID", message, HttpStatus.BAD_REQUEST);
    }
}
