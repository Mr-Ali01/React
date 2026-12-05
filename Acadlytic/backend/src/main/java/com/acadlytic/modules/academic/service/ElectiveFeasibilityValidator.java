package com.acadlytic.modules.academic.service;

import com.acadlytic.common.exception.AppException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

/**
 * Bounded dynamic-programming elective feasibility validator (IG-05-05).
 * Enforces exact credit achievability using integer hundredths without rounding,
 * bounded by both per-group state-space limits and publication-wide work budgets.
 */
@Component
public class ElectiveFeasibilityValidator {

    public static final int MAX_OPTIONS_PER_GROUP = 100;
    public static final int MAX_TARGET_HUNDREDTHS = 50_000; // 500.00 credits
    public static final long MAX_DP_STATES_PER_GROUP = 1_000_000L;
    public static final long MAX_TOTAL_DP_WORK_PER_PUBLICATION = 5_000_000L;

    public record ElectiveGroupCheckInput(
            String semesterLabel,
            String groupCode,
            int minSelectCount,
            int maxSelectCount,
            BigDecimal requiredCredits,
            List<BigDecimal> optionCredits
    ) {
    }

    public void validatePublicationGroups(List<ElectiveGroupCheckInput> groups) {
        long cumulativeWork = 0L;
        for (ElectiveGroupCheckInput group : groups) {
            cumulativeWork = validateSingleGroup(group, cumulativeWork);
        }
    }

    public long validateSingleGroup(ElectiveGroupCheckInput group, long cumulativeWorkSoFar) {
        String contextPrefix = group.semesterLabel() + " — Elective group " + group.groupCode() + ": ";
        int n = group.optionCredits() == null ? 0 : group.optionCredits().size();
        int minSelect = group.minSelectCount();
        int maxSelect = group.maxSelectCount();

        if (minSelect < 1 || maxSelect < minSelect) {
            throw new AppException(
                    "CURRICULUM_ELECTIVE_GROUP_INFEASIBLE",
                    contextPrefix + "invalid selection count bounds [" + minSelect + ".." + maxSelect + "].",
                    HttpStatus.BAD_REQUEST);
        }
        if (n < maxSelect) {
            throw new AppException(
                    "CURRICULUM_ELECTIVE_GROUP_INFEASIBLE",
                    contextPrefix + "requires up to " + maxSelect + " selections, but only " + n + " option(s) are assigned.",
                    HttpStatus.BAD_REQUEST);
        }
        if (n > MAX_OPTIONS_PER_GROUP) {
            throw new AppException(
                    "ELECTIVE_FEASIBILITY_COMPLEXITY_EXCEEDED",
                    contextPrefix + "assigned options (" + n + ") exceed technical validation limit (" + MAX_OPTIONS_PER_GROUP + ").",
                    HttpStatus.BAD_REQUEST);
        }

        int target = toHundredths(group.requiredCredits(), contextPrefix + "requiredCredits");
        if (target > MAX_TARGET_HUNDREDTHS) {
            throw new AppException(
                    "ELECTIVE_FEASIBILITY_COMPLEXITY_EXCEEDED",
                    contextPrefix + "required credits (" + group.requiredCredits() + ") exceed technical validation limit (500.00).",
                    HttpStatus.BAD_REQUEST);
        }

        int[] weights = new int[n];
        for (int i = 0; i < n; i++) {
            weights[i] = toHundredths(group.optionCredits().get(i), contextPrefix + "option credit");
        }

        // Early impossibility checks before DP allocation
        int[] sorted = Arrays.copyOf(weights, n);
        Arrays.sort(sorted);

        long minPossible = 0L;
        for (int i = 0; i < minSelect; i++) {
            minPossible += sorted[i];
        }
        long maxPossible = 0L;
        for (int i = n - maxSelect; i < n; i++) {
            maxPossible += sorted[i];
        }
        if (target < minPossible || target > maxPossible) {
            throw new AppException(
                    "CURRICULUM_ELECTIVE_GROUP_INFEASIBLE",
                    contextPrefix + "cannot achieve " + group.requiredCredits()
                            + " required credits with [" + minSelect + ".." + maxSelect + "] selections.",
                    HttpStatus.BAD_REQUEST);
        }

        // Overflow-safe state-space & work budget enforcement
        long stateSpace;
        long groupWork;
        try {
            long targetPlusOne = Math.addExact((long) target, 1L);
            stateSpace = Math.multiplyExact((long) maxSelect + 1L, targetPlusOne);
            groupWork = Math.multiplyExact(Math.multiplyExact((long) n, (long) maxSelect), targetPlusOne);
        } catch (ArithmeticException ex) {
            throw new AppException(
                    "ELECTIVE_FEASIBILITY_COMPLEXITY_EXCEEDED",
                    contextPrefix + "computational complexity exceeds technical budget.",
                    HttpStatus.BAD_REQUEST);
        }

        if (stateSpace > MAX_DP_STATES_PER_GROUP) {
            throw new AppException(
                    "ELECTIVE_FEASIBILITY_COMPLEXITY_EXCEEDED",
                    contextPrefix + "DP state space (" + stateSpace + ") exceeds limit (" + MAX_DP_STATES_PER_GROUP + ").",
                    HttpStatus.BAD_REQUEST);
        }

        long newCumulativeWork;
        try {
            newCumulativeWork = Math.addExact(cumulativeWorkSoFar, groupWork);
        } catch (ArithmeticException ex) {
            newCumulativeWork = Long.MAX_VALUE;
        }
        if (newCumulativeWork > MAX_TOTAL_DP_WORK_PER_PUBLICATION) {
            throw new AppException(
                    "ELECTIVE_FEASIBILITY_COMPLEXITY_EXCEEDED",
                    contextPrefix + "publication-wide elective feasibility work budget exceeded (" + MAX_TOTAL_DP_WORK_PER_PUBLICATION + ").",
                    HttpStatus.BAD_REQUEST);
        }

        boolean[][] dp = new boolean[maxSelect + 1][target + 1];
        dp[0][0] = true;
        for (int w : weights) {
            if (w > target) {
                continue;
            }
            for (int k = maxSelect; k >= 1; k--) {
                for (int s = target; s >= w; s--) {
                    if (dp[k - 1][s - w]) {
                        dp[k][s] = true;
                    }
                }
            }
        }

        boolean feasible = false;
        for (int k = minSelect; k <= maxSelect; k++) {
            if (dp[k][target]) {
                feasible = true;
                break;
            }
        }

        if (!feasible) {
            throw new AppException(
                    "CURRICULUM_ELECTIVE_GROUP_INFEASIBLE",
                    contextPrefix + "cannot achieve " + group.requiredCredits()
                            + " required credits with [" + minSelect + ".." + maxSelect + "] selections.",
                    HttpStatus.BAD_REQUEST);
        }
        return newCumulativeWork;
    }

    private static int toHundredths(BigDecimal value, String fieldLabel) {
        if (value == null || value.compareTo(BigDecimal.ZERO) < 0) {
            throw new AppException(
                    "CURRICULUM_ELECTIVE_GROUP_INFEASIBLE",
                    fieldLabel + " must be non-negative.",
                    HttpStatus.BAD_REQUEST);
        }
        try {
            return value.movePointRight(2).intValueExact();
        } catch (ArithmeticException ex) {
            throw new AppException(
                    "CURRICULUM_ELECTIVE_GROUP_INFEASIBLE",
                    fieldLabel + " must have at most 2 decimal places.",
                    HttpStatus.BAD_REQUEST);
        }
    }
}
