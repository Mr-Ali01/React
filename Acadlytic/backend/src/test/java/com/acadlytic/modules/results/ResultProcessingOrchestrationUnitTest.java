package com.acadlytic.modules.results;

import com.acadlytic.modules.results.dto.ResultProcessingDtos.ProcessingPartitionSelectionItem;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ResultProcessingOrchestrationUnitTest {

    @Test
    void partitionSelectionDeduplication_isDeterministicRegardlessOfInputOrder() throws Exception {
        ProcessingPartitionSelectionItem p1 = new ProcessingPartitionSelectionItem(
                10L, "P1", 1, 0, "v1", "d1");
        ProcessingPartitionSelectionItem p2 = new ProcessingPartitionSelectionItem(
                20L, "P2", 1, 0, "v2", "d2");

        Method dedupe = com.acadlytic.modules.results.service.ResultProcessingOrchestratorService.class
                .getDeclaredMethod("dedupeSorted", List.class);
        dedupe.setAccessible(true);

        @SuppressWarnings("unchecked")
        List<ProcessingPartitionSelectionItem> fwd = (List<ProcessingPartitionSelectionItem>) dedupe.invoke(null, List.of(p1, p2, p1));
        @SuppressWarnings("unchecked")
        List<ProcessingPartitionSelectionItem> rev = (List<ProcessingPartitionSelectionItem>) dedupe.invoke(null, List.of(p2, p1));

        assertThat(fwd).hasSize(2).containsExactlyElementsOf(rev);
    }
}
