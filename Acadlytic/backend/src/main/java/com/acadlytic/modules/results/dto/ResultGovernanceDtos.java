package com.acadlytic.modules.results.dto;

import com.acadlytic.modules.results.dto.ResultPolicyDtos.DisplayPreference;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.EvidenceStatus;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class ResultGovernanceDtos {
    private ResultGovernanceDtos() {}

    public enum Operation { GLOBAL, CUSTOM, RESTORE_INHERITANCE, HISTORICAL }
    public enum AssignmentKind { INHERITED, CUSTOM, RETAINED }
    public enum Decision { APPLY, REPLACE_CUSTOM, RESTORE, RETAIN, PRESERVE, UNCONFIGURED, INCOMPATIBLE }

    public record ScopeKey(long courseId, Long authorityScopeId) {}
    public record Selection(@NotNull @Positive Long courseId, boolean replaceCustom, @Positive Long authorityScopeId) {
        public ScopeKey key() {
            return new ScopeKey(courseId, authorityScopeId);
        }
    }
    public record HistoricalApplicability(@NotNull LocalDate academicFrom, @NotNull LocalDate academicTo,
                                          @NotNull EvidenceStatus evidenceStatus, @NotBlank @Size(max = 500) String evidence) {}
    public record ImpactCommand(@NotNull Operation operation, @Positive Long draftId,
                                @PositiveOrZero Long expectedVersion,
                                @NotNull @Size(max = 500) List<@NotNull @Valid Selection> selections,
                                @Valid HistoricalApplicability historicalApplicability) {}
    public record ActivationCommand(@NotNull @Positive Long impactId, @PositiveOrZero Long expectedVersion,
                                    @NotNull @Pattern(regexp = "[0-9a-f]{64}") String confirmationDigest,
                                    boolean confirmed, @NotBlank @Size(max = 500) String reason,
                                    @NotNull @Pattern(regexp = "[A-Za-z0-9._:-]{1,100}") String idempotencyKey) {}
    public record DisplayCommand(@PositiveOrZero Long expectedVersion,
                                 @NotNull @Size(max = 30) List<@NotNull @Valid DisplayPreference> preferences) {}

    public record Difference(String field, JsonNode before, JsonNode after) {}
    public record Comparison(Long beforeVersionId, long afterVersionId, List<Difference> differences) {}
    public record CourseDecision(long courseId, Long authorityScopeId, Decision decision, Long beforeVersionId,
                                 Long afterVersionId, AssignmentKind beforeKind, String applicability) {
        public ScopeKey key() {
            return new ScopeKey(courseId, authorityScopeId);
        }
    }
    public record ImpactReview(Comparison comparison, List<Comparison> scopedComparisons,
                               List<CourseDecision> courses, int applicableCourses,
                               int selectedEligibleCourses, int selectedEligibleScopes, int retainedCourses, int preservedCustomCourses,
                               int customReplacements, int incompatibleOrUnresolvedCourses, int distinctStudents,
                               int distinctEnrollments, List<Long> deferredCourseIds, List<ScopeKey> deferredScopes,
                               String resultCandidates, String metricCandidates, String downstreamDependencies) {}
    public record Preview(long id, ImpactCommand command, long policyVersionId, ImpactReview review,
                          Instant expiresAt, String confirmationDigest) {}
    public record Receipt(long id, long impactId, long policyVersionId, Operation operation,
                          Instant effectiveAt, List<Long> deferredCourseIds, List<CourseDecision> affectedScopes,
                          HistoricalApplicability historicalApplicability) {}
    public record PolicyBinding(long examContextId, long policyVersionId, Long assignmentId, long activationId,
                                Instant resolvedAt) {}
    public record Resolution(String status, PolicyBinding binding) {}
    public record CourseAssignment(long courseId, String code, String name, String status, AssignmentKind kind,
                                   Long policyVersionId, CourseDisplay display, List<ScopedAssignment> scopes) {}
    public record ScopedAssignment(long authorityScopeId, long authorityId, long regulationId, Long curriculumId,
                                   Long batchId, Long academicYearId, String status, AssignmentKind kind,
                                   Long policyVersionId, List<DisplayPreference> displayPreferences) {}
    public record Assignments(Long globalDefaultVersionId, Page<CourseAssignment> courses) {}
    public record CourseDisplay(long courseId, Long version, List<DisplayPreference> preferences) {}
    public record Audit(long id, long actorUserId, String action, String outcome, JsonNode metadata, Instant at) {}
}
