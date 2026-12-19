package com.acadlytic.modules.results;

import com.acadlytic.modules.results.dto.ResultRecalculationDtos.RecalculationAttemptSelection;
import com.acadlytic.modules.results.service.ResultRecalculationService;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ResultRecalculationUnitTest {

    @Test
    @SuppressWarnings("unchecked")
    void attemptSelectionDeduplication_isDeterministicRegardlessOfInputOrder() throws Exception {
        Method m = ResultRecalculationService.class.getDeclaredMethod("dedupeSortedSelections", List.class);
        m.setAccessible(true);

        RecalculationAttemptSelection a1 = new RecalculationAttemptSelection(10L, 0L, 100L, 5L);
        RecalculationAttemptSelection a2 = new RecalculationAttemptSelection(20L, 1L, 200L, 6L);

        List<RecalculationAttemptSelection> forward = (List<RecalculationAttemptSelection>) m.invoke(null, List.of(a1, a2, a1));
        List<RecalculationAttemptSelection> reverse = (List<RecalculationAttemptSelection>) m.invoke(null, List.of(a2, a1));

        assertThat(forward).hasSize(2).isEqualTo(reverse);
        assertThat(forward.get(0).attemptId()).isEqualTo(10L);
        assertThat(forward.get(1).attemptId()).isEqualTo(20L);
    }
}
