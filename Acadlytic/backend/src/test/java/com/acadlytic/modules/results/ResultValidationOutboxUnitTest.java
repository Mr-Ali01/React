package com.acadlytic.modules.results;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.results.dto.ResultValidationDtos.*;
import com.acadlytic.modules.results.repository.ResultValidationRepository;
import com.acadlytic.modules.results.service.ResultValidationOutboxService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ResultValidationOutboxUnitTest {

    private static final String DIGEST_A = "a".repeat(64);
    private static final String DIGEST_B = "b".repeat(64);

    @Mock
    private ResultValidationRepository repository;

    private ValidationOutboxView sampleRow(long id, long gen, ValidationOutboxStatus status, String payloadDigest) {
        Instant now = Instant.now();
        return new ValidationOutboxView(
                id, 1L, 10L, 1, 0, "PART-1",
                ValidationTriggerKind.STAGING_CONFIRMED, gen, "dedup-" + gen, "idem-1",
                payloadDigest, DIGEST_A, status, 1, "tok-1",
                now.plusSeconds(120), now, null, null, now, now, 0L);
    }

    @Test
    void autoWorkerDisabledByDefaultAndConflictingIdempotencyKeyRejected() {
        ResultValidationOutboxService service = new ResultValidationOutboxService(repository, false);
        assertThat(service.isAutoWorkerEnabled()).isFalse();

        ValidationOutboxView existing = sampleRow(1L, 1L, ValidationOutboxStatus.PENDING, "different-digest");
        when(repository.findOutboxByIdempotencyKey(1L, "idem-1")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.enqueue(1L, new ValidationEnqueueCommand(
                10L, 1, 0, "PART-1", ValidationTriggerKind.STAGING_CONFIRMED, DIGEST_A, "idem-1", 5L)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("different validation request");
    }

    @Test
    void manualRevalidationAllowsRepeatedUnchangedRequestAndSupersedesOlderGeneration() {
        ResultValidationOutboxService service = new ResultValidationOutboxService(repository, false);
        when(repository.nextRequestGeneration(1L, 10L, "PART-1")).thenReturn(2L);
        when(repository.insertOutbox(eq(1L), any(), eq(2L), anyString(), anyString(), any())).thenReturn(22L);
        when(repository.findOutboxById(1L, 22L))
                .thenReturn(Optional.of(sampleRow(22L, 2L, ValidationOutboxStatus.PENDING, "d")));

        ValidationOutboxView created = service.enqueue(1L, new ValidationEnqueueCommand(
                10L, 1, 0, "PART-1", ValidationTriggerKind.MANUAL_REVALIDATION, DIGEST_A, null, 5L));

        assertThat(created.requestGeneration()).isEqualTo(2L);
        verify(repository).markSupersededIfOlderGeneration(eq(1L), eq(10L), eq("PART-1"), eq(2L), any());
    }

    @Test
    void claimBatchCappedAt20AndStaleGenerationOrFencedClaimRejected() {
        ResultValidationOutboxService service = new ResultValidationOutboxService(repository, false);
        when(repository.lockClaimableRows(eq(20), any())).thenReturn(List.of());
        assertThat(service.claimBatch(50)).isEmpty();
        verify(repository).lockClaimableRows(eq(20), any());

        ValidationOutboxView staleRow = sampleRow(1L, 1L, ValidationOutboxStatus.PROCESSING, "d");
        when(repository.findOutboxById(1L, 1L)).thenReturn(Optional.of(staleRow));
        when(repository.latestGeneration(1L, 10L, "PART-1")).thenReturn(2L);

        assertThatThrownBy(() -> service.completeClaimed(1L, 1L, "tok-1"))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Superseded validation generation");

        when(repository.latestGeneration(1L, 10L, "PART-1")).thenReturn(1L);
        when(repository.completeIfClaimValid(eq(1L), eq(1L), eq("expired-tok"), any())).thenReturn(0);
        assertThatThrownBy(() -> service.completeClaimed(1L, 1L, "expired-tok"))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Expired, missing, or superseded worker claim");
    }

    @Test
    void recordFailureAppliesBoundedRetryAndTerminalFailureAtMaxAttempts() {
        ResultValidationOutboxService service = new ResultValidationOutboxService(repository, false);
        ValidationOutboxView processing = sampleRow(1L, 1L, ValidationOutboxStatus.PROCESSING, DIGEST_B);
        ValidationOutboxView failed = sampleRow(1L, 1L, ValidationOutboxStatus.FAILED, DIGEST_B);
        when(repository.findOutboxById(1L, 1L)).thenReturn(Optional.of(processing), Optional.of(failed));
        when(repository.recordFailureIfClaimValid(eq(1L), eq(1L), eq("tok-1"), eq(5),
                eq("ERR_IO"), eq("timeout"), any(), any())).thenReturn(1);

        ValidationOutboxView result = service.recordFailure(1L, 1L, "tok-1", "ERR_IO", "timeout");
        assertThat(result.status()).isEqualTo(ValidationOutboxStatus.FAILED);
    }
}
