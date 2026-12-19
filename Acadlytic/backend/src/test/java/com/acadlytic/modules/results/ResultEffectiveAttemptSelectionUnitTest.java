package com.acadlytic.modules.results;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.DecimalText;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.EvidenceStatus;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.*;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository.AttemptCandidateRow;
import com.acadlytic.modules.results.service.ResultEffectiveAttemptSelectionService;
import com.acadlytic.modules.results.service.ResultEffectiveAttemptSelectionService.SelectionPlan;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ResultEffectiveAttemptSelectionUnitTest {

    private final ResultEffectiveAttemptSelectionService service =
            new ResultEffectiveAttemptSelectionService(null, null, new ObjectMapper());

    private static PolicyProcessingRuleView rule(AttemptSelectionRule sel, ProcessingRuleState state, EvidenceStatus ev) {
        return new PolicyProcessingRuleView(
                1L, 1L, 1L, state, sel, DiscrepancyDispositionRule.REVIEW_REQUIRED,
                null, PreferredSource.CALCULATED, ev, "Policy", 1L, Instant.now(),
                state == ProcessingRuleState.SEALED ? Instant.now() : null, 0L);
    }

    private static AttemptCandidateRow row(
            long attId, ExamKind kind, int attNum, LocalDate date,
            long revId, int revNum, FinalityState fin, DiscrepancyState revDisc,
            long soId, String marks, String gp, String grade, String outcome, String subjDisc) {
        return new AttemptCandidateRow(
                attId, kind, attNum, date, revId, revNum, 1L, fin, revDisc, soId,
                marks == null ? null : new DecimalText(marks),
                new DecimalText("100"),
                gp == null ? null : new DecimalText(gp),
                grade, outcome, subjDisc);
    }

    @Test
    void regularFail_thenSupplementaryPass_underLatestAndBestAndOriginal() {
        List<AttemptCandidateRow> rows = List.of(
                row(10L, ExamKind.REGULAR, 1, LocalDate.of(2026, 11, 15), 101L, 1, FinalityState.FINAL, DiscrepancyState.NONE, 1001L, "32", "0", "F", "FAIL", "NONE"),
                row(20L, ExamKind.SUPPLEMENTARY, 2, LocalDate.of(2027, 3, 15), 201L, 1, FinalityState.FINAL, DiscrepancyState.NONE, 2001L, "66", "7", "B", "PASS", "NONE")
        );

        SelectionPlan latest = service.evaluateSelectionPlan(rule(AttemptSelectionRule.LATEST_ELIGIBLE, ProcessingRuleState.SEALED, EvidenceStatus.VERIFIED), rows);
        assertThat(latest.winner().attemptId()).isEqualTo(20L);
        assertThat(latest.reasonCode()).isEqualTo("SELECTED_LATEST_ELIGIBLE");

        SelectionPlan best = service.evaluateSelectionPlan(rule(AttemptSelectionRule.BEST_ELIGIBLE, ProcessingRuleState.SEALED, EvidenceStatus.VERIFIED), rows);
        assertThat(best.winner().attemptId()).isEqualTo(20L);

        SelectionPlan original = service.evaluateSelectionPlan(rule(AttemptSelectionRule.ORIGINAL_ELIGIBLE, ProcessingRuleState.SEALED, EvidenceStatus.VERIFIED), rows);
        assertThat(original.winner().attemptId()).isEqualTo(10L);
        assertThat(original.winner().effectiveOutcome()).isEqualTo("FAIL");
    }

    @Test
    void improvementAttempt_higherAndLowerScores_respectPolicyRule() {
        // Attempt 1 (Regular PASS 75), Attempt 2 (Improvement PASS 68 - lower!), Attempt 3 (Improvement PASS 81 - higher)
        List<AttemptCandidateRow> lowerImp = List.of(
                row(10L, ExamKind.REGULAR, 1, LocalDate.of(2026, 11, 15), 101L, 1, FinalityState.FINAL, DiscrepancyState.NONE, 1001L, "75", "8", "A", "PASS", "NONE"),
                row(20L, ExamKind.IMPROVEMENT, 2, LocalDate.of(2027, 4, 10), 201L, 1, FinalityState.FINAL, DiscrepancyState.NONE, 2001L, "68", "7", "B", "PASS", "NONE")
        );

        // BEST_ELIGIBLE retains Attempt 1 (75); LATEST_ELIGIBLE takes Attempt 2 (68)
        assertThat(service.evaluateSelectionPlan(rule(AttemptSelectionRule.BEST_ELIGIBLE, ProcessingRuleState.SEALED, EvidenceStatus.VERIFIED), lowerImp)
                .winner().attemptId()).isEqualTo(10L);
        assertThat(service.evaluateSelectionPlan(rule(AttemptSelectionRule.LATEST_ELIGIBLE, ProcessingRuleState.SEALED, EvidenceStatus.VERIFIED), lowerImp)
                .winner().attemptId()).isEqualTo(20L);

        // Deterministic tie-breaking: same outcome & marks -> latest examDate/attemptNumber wins
        List<AttemptCandidateRow> tie = List.of(
                row(10L, ExamKind.REGULAR, 1, LocalDate.of(2026, 11, 15), 101L, 1, FinalityState.FINAL, DiscrepancyState.NONE, 1001L, "75", "8", "A", "PASS", "NONE"),
                row(20L, ExamKind.IMPROVEMENT, 2, LocalDate.of(2027, 4, 10), 201L, 1, FinalityState.FINAL, DiscrepancyState.NONE, 2001L, "75", "8", "A", "PASS", "NONE")
        );
        assertThat(service.evaluateSelectionPlan(rule(AttemptSelectionRule.BEST_ELIGIBLE, ProcessingRuleState.SEALED, EvidenceStatus.VERIFIED), tie)
                .winner().attemptId()).isEqualTo(20L);
    }

    @Test
    void dv0906_unresolvedDiscrepancyExcluded_andAmendedRevisionTakesPrecedenceWithinAttempt() {
        // Attempt 1 has R1=70 (FINAL) and R2=74 (FINAL, amended). Attempt 2 has 95 marks but REVIEW_REQUIRED -> MUST be excluded!
        List<AttemptCandidateRow> rows = List.of(
                row(10L, ExamKind.REGULAR, 1, LocalDate.of(2026, 11, 15), 101L, 1, FinalityState.FINAL, DiscrepancyState.NONE, 1001L, "70", "8", "A", "PASS", "NONE"),
                row(10L, ExamKind.REGULAR, 1, LocalDate.of(2026, 11, 15), 102L, 2, FinalityState.FINAL, DiscrepancyState.NONE, 1002L, "74", "8", "A", "PASS", "NONE"),
                row(20L, ExamKind.IMPROVEMENT, 2, LocalDate.of(2027, 4, 10), 201L, 1, FinalityState.PROVISIONAL, DiscrepancyState.REVIEW_REQUIRED, 2001L, "95", "10", "O", "PASS", "REVIEW_REQUIRED")
        );

        SelectionPlan plan = service.evaluateSelectionPlan(rule(AttemptSelectionRule.BEST_ELIGIBLE, ProcessingRuleState.SEALED, EvidenceStatus.VERIFIED), rows);
        assertThat(plan.winner().attemptId()).isEqualTo(10L);
        assertThat(plan.winner().revisionId()).isEqualTo(102L);
        assertThat(plan.audits()).anyMatch(a -> a.attemptId() == 20L && !a.eligible() && "REVISION_DISCREPANCY_REVIEW_REQUIRED".equals(a.exclusionReason()));

        // When ONLY BLOCKING / REVIEW_REQUIRED candidates exist -> fail closed
        List<AttemptCandidateRow> onlyBlocked = List.of(
                row(30L, ExamKind.REGULAR, 1, LocalDate.of(2026, 11, 15), 301L, 1, FinalityState.PROVISIONAL, DiscrepancyState.BLOCKED, 3001L, null, null, null, null, "BLOCKING")
        );
        assertThatThrownBy(() -> service.evaluateSelectionPlan(
                rule(AttemptSelectionRule.LATEST_ELIGIBLE, ProcessingRuleState.SEALED, EvidenceStatus.VERIFIED), onlyBlocked))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("excluded");
    }

    @Test
    void dv0902_missingUnsealedContradictoryOrExplicitBlockedRule_failsClosed() {
        List<AttemptCandidateRow> rows = List.of(
                row(10L, ExamKind.REGULAR, 1, LocalDate.of(2026, 11, 15), 101L, 1, FinalityState.FINAL, DiscrepancyState.NONE, 1001L, "70", "8", "A", "PASS", "NONE")
        );

        assertThatThrownBy(() -> service.evaluateSelectionPlan(null, rows))
                .isInstanceOf(AppException.class);
        assertThatThrownBy(() -> service.evaluateSelectionPlan(
                rule(AttemptSelectionRule.LATEST_ELIGIBLE, ProcessingRuleState.DRAFT, EvidenceStatus.VERIFIED), rows))
                .isInstanceOf(AppException.class).hasMessageContaining("SEALED");
        assertThatThrownBy(() -> service.evaluateSelectionPlan(
                rule(AttemptSelectionRule.LATEST_ELIGIBLE, ProcessingRuleState.SEALED, EvidenceStatus.CONTRADICTORY), rows))
                .isInstanceOf(AppException.class).hasMessageContaining("evidenceStatus");
        assertThatThrownBy(() -> service.evaluateSelectionPlan(
                rule(AttemptSelectionRule.EXPLICIT_BLOCKED, ProcessingRuleState.SEALED, EvidenceStatus.VERIFIED), rows))
                .isInstanceOf(AppException.class).hasMessageContaining("EXPLICIT_BLOCKED");
    }

    @Test
    void obs94_01_02_incomparableScales_andNoFallbackToSupersededRevision() {
        // OBS-94-01: Incomparable maxMarks (100 vs 50) under BEST_ELIGIBLE must fail closed
        AttemptCandidateRow outOf100 = new AttemptCandidateRow(
                10L, ExamKind.REGULAR, 1, LocalDate.of(2026, 11, 15), 101L, 1, 1L,
                FinalityState.FINAL, DiscrepancyState.NONE, 1001L,
                new DecimalText("80"), new DecimalText("100"), new DecimalText("8"), "A", "PASS", "NONE");
        AttemptCandidateRow outOf50 = new AttemptCandidateRow(
                20L, ExamKind.SUPPLEMENTARY, 2, LocalDate.of(2027, 3, 15), 201L, 1, 1L,
                FinalityState.FINAL, DiscrepancyState.NONE, 2001L,
                new DecimalText("45"), new DecimalText("50"), new DecimalText("9"), "O", "PASS", "NONE");
        assertThatThrownBy(() -> service.evaluateSelectionPlan(
                rule(AttemptSelectionRule.BEST_ELIGIBLE, ProcessingRuleState.SEALED, EvidenceStatus.VERIFIED),
                List.of(outOf100, outOf50)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("differing maximum marks");

        // OBS-94-02: If R1 (FINAL) is followed by R2 (CANCELLED) on the same attempt, R1 must NOT become effective via unauthorized fallback
        List<AttemptCandidateRow> cancelledLatestRev = List.of(
                row(10L, ExamKind.REGULAR, 1, LocalDate.of(2026, 11, 15), 101L, 1, FinalityState.FINAL, DiscrepancyState.NONE, 1001L, "70", "8", "A", "PASS", "NONE"),
                row(10L, ExamKind.REGULAR, 1, LocalDate.of(2026, 11, 15), 102L, 2, FinalityState.CANCELLED, DiscrepancyState.NONE, 1002L, "70", "8", "A", "PASS", "NONE")
        );
        assertThatThrownBy(() -> service.evaluateSelectionPlan(
                rule(AttemptSelectionRule.LATEST_ELIGIBLE, ProcessingRuleState.SEALED, EvidenceStatus.VERIFIED),
                cancelledLatestRev))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("excluded");
    }
}
