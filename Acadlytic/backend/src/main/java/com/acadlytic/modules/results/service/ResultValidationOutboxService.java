package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.results.dto.ResultValidationDtos.*;
import com.acadlytic.modules.results.repository.ResultValidationRepository;
import com.acadlytic.modules.results.repository.ResultValidationRepository.ConfirmedPartitionRef;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Module 8.1: Durable validation outbox foundation.
 * Provides transaction-compatible enqueue, monotonic request generations,
 * SKIP LOCKED claiming, lease expiration, claim-token fencing, and bounded retries.
 * Automatic execution remains disabled until Module 8.6.
 */
@Service
public class ResultValidationOutboxService {
    public static final int MAX_CLAIM_BATCH = 20;
    public static final int LEASE_SECONDS = 120;
    public static final int MAX_ATTEMPTS = 5;

    private final ResultValidationRepository repository;
    private final boolean autoWorkerEnabled;
    private final Clock clock;

    @Autowired
    public ResultValidationOutboxService(
            ResultValidationRepository repository,
            @Value("${app.results.validation.auto-worker.enabled:false}") boolean autoWorkerEnabled) {
        this(repository, autoWorkerEnabled, Clock.systemUTC());
    }

    ResultValidationOutboxService(
            ResultValidationRepository repository,
            boolean autoWorkerEnabled,
            Clock clock) {
        this.repository = repository;
        this.autoWorkerEnabled = autoWorkerEnabled;
        this.clock = clock;
    }

    public boolean isAutoWorkerEnabled() {
        return autoWorkerEnabled;
    }

    public boolean isOutboxSchemaPresent() {
        return repository.outboxTableExists();
    }

    @Transactional
    public ValidationOutboxView enqueue(long collegeId, ValidationEnqueueCommand command) {
        if (collegeId <= 0 || command == null) {
            throw new AppException("VALIDATION_OUTBOX_INVALID", "Valid tenant and enqueue command are required.",
                    HttpStatus.BAD_REQUEST);
        }
        String payloadDigest = sha256(
                collegeId + "|" + command.candidateId() + "|" + command.candidateRevision() + "|" +
                        command.correctionRevision() + "|" + command.partitionKey() + "|" +
                        command.triggerKind().name() + "|" + command.dependencyDigest());

        if (command.idempotencyKey() != null && !command.idempotencyKey().isBlank()) {
            Optional<ValidationOutboxView> existingByKey =
                    repository.findOutboxByIdempotencyKey(collegeId, command.idempotencyKey());
            if (existingByKey.isPresent()) {
                ValidationOutboxView existing = existingByKey.get();
                if (!payloadDigest.equals(existing.requestPayloadDigest())) {
                    throw new AppException("VALIDATION_IDEMPOTENCY_CONFLICT",
                            "Idempotency key was already used for a different validation request.",
                            HttpStatus.CONFLICT);
                }
                return existing;
            }
        }

        // Intentional manual revalidation of unchanged data includes generation/nonce when explicit;
        // automatic triggers deduplicate identical (candidate, revision, correction, partition, trigger, dependency).
        boolean allowRepeated = command.triggerKind() == ValidationTriggerKind.MANUAL_REVALIDATION
                || command.triggerKind() == ValidationTriggerKind.MANUAL_RETRY;
        long nextGen = repository.nextRequestGeneration(collegeId, command.candidateId(), command.partitionKey());
        String dedupInput = allowRepeated ? payloadDigest + "|gen=" + nextGen : payloadDigest;
        String dedupKey = sha256(dedupInput);

        if (!allowRepeated) {
            Optional<ValidationOutboxView> existingByDedup = repository.findOutboxByDedupKey(collegeId, dedupKey);
            if (existingByDedup.isPresent()) {
                return existingByDedup.get();
            }
        }

        Instant now = clock.instant();
        repository.markSupersededIfOlderGeneration(
                collegeId, command.candidateId(), command.partitionKey(), nextGen, now);
        long id = repository.insertOutbox(collegeId, command, nextGen, dedupKey, payloadDigest, now);
        return repository.findOutboxById(collegeId, id)
                .orElseThrow(() -> new AppException("OUTBOX_NOT_FOUND", "Inserted outbox row not found.",
                        HttpStatus.INTERNAL_SERVER_ERROR));
    }

    @Transactional
    public List<ValidationOutboxView> claimBatch(int requestedLimit) {
        int limit = Math.min(Math.max(1, requestedLimit), MAX_CLAIM_BATCH);
        Instant now = clock.instant();
        Instant leaseExpiry = now.plusSeconds(LEASE_SECONDS);
        List<ValidationOutboxView> locked = repository.lockClaimableRows(limit, now);
        List<ValidationOutboxView> claimed = new ArrayList<>(locked.size());
        for (ValidationOutboxView row : locked) {
            String token = UUID.randomUUID().toString();
            repository.markClaimed(row.id(), row.collegeId(), token, leaseExpiry, now);
            repository.findOutboxById(row.collegeId(), row.id()).ifPresent(claimed::add);
        }
        return claimed;
    }

    @Transactional
    public void completeClaimed(long collegeId, long outboxId, String claimToken) {
        ValidationOutboxView row = repository.findOutboxById(collegeId, outboxId)
                .orElseThrow(() -> new AppException("OUTBOX_NOT_FOUND", "Validation outbox entry not found.",
                        HttpStatus.NOT_FOUND));
        long latestGen = repository.latestGeneration(collegeId, row.candidateId(), row.partitionKey());
        if (row.requestGeneration() < latestGen) {
            throw new AppException("VALIDATION_STALE_GENERATION",
                    "Superseded validation generation cannot publish results.",
                    HttpStatus.CONFLICT);
        }
        int updated = repository.completeIfClaimValid(outboxId, collegeId, claimToken, clock.instant());
        if (updated == 0) {
            throw new AppException("VALIDATION_CLAIM_FENCED",
                    "Expired, missing, or superseded worker claim cannot complete validation.",
                    HttpStatus.CONFLICT);
        }
    }

    @Transactional
    public ValidationOutboxView recordFailure(
            long collegeId, long outboxId, String claimToken, String errorCode, String errorMessage) {
        ValidationOutboxView current = repository.findOutboxById(collegeId, outboxId)
                .orElseThrow(() -> new AppException("OUTBOX_NOT_FOUND", "Validation outbox entry not found.",
                        HttpStatus.NOT_FOUND));
        Instant now = clock.instant();
        long backoffSeconds = Math.min(300L, 10L * (1L << Math.min(4, current.attemptCount())));
        int updated = repository.recordFailureIfClaimValid(
                outboxId, collegeId, claimToken, MAX_ATTEMPTS,
                errorCode, truncate(errorMessage, 500), now.plusSeconds(backoffSeconds), now);
        if (updated == 0) {
            throw new AppException("VALIDATION_CLAIM_FENCED",
                    "Expired or invalid worker claim cannot record failure.",
                    HttpStatus.CONFLICT);
        }
        return repository.findOutboxById(collegeId, outboxId).orElseThrow();
    }

    @Transactional(readOnly = true)
    public List<ConfirmedPartitionRef> discoverUnvalidatedConfirmedPartitions(long collegeId, int limit) {
        return repository.findConfirmedPartitionsWithoutValidation(collegeId, Math.min(Math.max(1, limit), 100));
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
