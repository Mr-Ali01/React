package com.acadlytic.modules.academic;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.ElectiveFeasibilityValidator;
import com.acadlytic.modules.academic.service.ElectiveFeasibilityValidator.ElectiveGroupCheckInput;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ElectiveFeasibilityValidatorUnitTest {

    private final ElectiveFeasibilityValidator validator = new ElectiveFeasibilityValidator();

    @Test
    void acceptsExactFractionalAndZeroCreditCombinationsWithinSelectionBounds() {
        ElectiveGroupCheckInput fractional = new ElectiveGroupCheckInput(
                "Semester 1",
                "EL-FRAC",
                1,
                2,
                new BigDecimal("5.50"),
                List.of(new BigDecimal("1.50"), new BigDecimal("4.00"), new BigDecimal("3.00")));
        assertThatCode(() -> validator.validatePublicationGroups(List.of(fractional))).doesNotThrowAnyException();

        ElectiveGroupCheckInput withZeroCredit = new ElectiveGroupCheckInput(
                "Semester 2",
                "EL-ZERO",
                2,
                2,
                new BigDecimal("3.00"),
                List.of(new BigDecimal("0.00"), new BigDecimal("3.00"), new BigDecimal("2.00")));
        assertThatCode(() -> validator.validatePublicationGroups(List.of(withZeroCredit))).doesNotThrowAnyException();
    }

    @Test
    void rejectsInfeasibleThreePlusThreePlusThreeForFourCreditsAndInsufficientOptions() {
        ElectiveGroupCheckInput infeasibleSum = new ElectiveGroupCheckInput(
                "Semester 1",
                "EL-1",
                1,
                1,
                new BigDecimal("4.00"),
                List.of(new BigDecimal("3.00"), new BigDecimal("3.00"), new BigDecimal("3.00")));

        assertThatThrownBy(() -> validator.validatePublicationGroups(List.of(infeasibleSum)))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo("CURRICULUM_ELECTIVE_GROUP_INFEASIBLE");

        ElectiveGroupCheckInput insufficientOptions = new ElectiveGroupCheckInput(
                "Semester 1",
                "EL-2",
                1,
                3,
                new BigDecimal("4.00"),
                List.of(new BigDecimal("2.00"), new BigDecimal("2.00")));

        assertThatThrownBy(() -> validator.validatePublicationGroups(List.of(insufficientOptions)))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo("CURRICULUM_ELECTIVE_GROUP_INFEASIBLE");
    }

    @Test
    void rejectsPathologicalComplexityAndAggregatePublicationBudgetDistinctly() {
        List<BigDecimal> tooManyOptions = Collections.nCopies(
                ElectiveFeasibilityValidator.MAX_OPTIONS_PER_GROUP + 1, new BigDecimal("1.00"));
        ElectiveGroupCheckInput overOptionLimit = new ElectiveGroupCheckInput(
                "Semester 1", "EL-BIG", 1, 2, new BigDecimal("2.00"), tooManyOptions);

        assertThatThrownBy(() -> validator.validatePublicationGroups(List.of(overOptionLimit)))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo("ELECTIVE_FEASIBILITY_COMPLEXITY_EXCEEDED");

        // State-space budget exceeded: 45 options * 25 maxSelect * 1001 target > 1,000,000 states per group?
        // Here target=100.00 (10001) and maxSelect=100 => stateSpace = 101 * 10001 = 1,010,101 > 1,000,000
        List<BigDecimal> hundredOnes = Collections.nCopies(100, new BigDecimal("1.00"));
        ElectiveGroupCheckInput overStateSpace = new ElectiveGroupCheckInput(
                "Semester 1", "EL-STATE", 100, 100, new BigDecimal("100.00"), hundredOnes);
        assertThatThrownBy(() -> validator.validatePublicationGroups(List.of(overStateSpace)))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo("ELECTIVE_FEASIBILITY_COMPLEXITY_EXCEEDED");

        // Aggregate publication work budget exceeded across multiple groups
        List<BigDecimal> fiftyOptions = Collections.nCopies(50, new BigDecimal("1.00"));
        ElectiveGroupCheckInput heavyGroup = new ElectiveGroupCheckInput(
                "Semester 1", "EL-WORK", 10, 20, new BigDecimal("20.00"), fiftyOptions);
        long singleWork = validator.validateSingleGroup(heavyGroup, 0L);
        assertThat(singleWork).isGreaterThan(0L);

        List<ElectiveGroupCheckInput> manyHeavyGroups = Collections.nCopies(3, heavyGroup);
        assertThatThrownBy(() -> validator.validatePublicationGroups(manyHeavyGroups))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo("ELECTIVE_FEASIBILITY_COMPLEXITY_EXCEEDED");
    }
}
