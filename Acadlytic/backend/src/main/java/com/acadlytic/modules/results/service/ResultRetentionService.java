package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.colleges.storage.DocumentStorageService;
import com.acadlytic.modules.results.dto.ResultStagingDtos.*;
import com.acadlytic.modules.results.repository.ResultStagingRepository;
import com.acadlytic.modules.results.repository.ResultStagingRepository.CandidateRow;
import com.acadlytic.modules.results.repository.ResultStagingRepository.SourceRecord;
import com.acadlytic.security.SecurityContextService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class ResultRetentionService {
    private static final long TEMP_PREVIEW_DAYS = 7;
    private static final long FAILED_PARSE_DAYS = 7;
    private static final long MANUAL_DRAFT_DAYS = 30;
    private static final long CONFIRMED_SOURCE_DAYS = 365;

    private final ResultStagingRepository repository;
    private final DocumentStorageService storage;
    private final AcademicTenantSupport tenant;
    private final SecurityContextService security;
    private final boolean retentionCleanupEnabled;

    public ResultRetentionService(
            ResultStagingRepository repository,
            DocumentStorageService storage,
            AcademicTenantSupport tenant,
            SecurityContextService security,
            @Value("${app.results.staging.retention-cleanup.enabled:false}") boolean retentionCleanupEnabled) {
        this.repository = repository;
        this.storage = storage;
        this.tenant = tenant;
        this.security = security;
        this.retentionCleanupEnabled = retentionCleanupEnabled;
    }

    public Instant computeExpiry(RetentionClass retentionClass, Instant activityTime, Instant existingExpiry) {
        long days = switch (retentionClass) {
            case TEMP_PREVIEW -> TEMP_PREVIEW_DAYS;
            case FAILED_PARSE -> FAILED_PARSE_DAYS;
            case MANUAL_DRAFT -> MANUAL_DRAFT_DAYS;
            case CONFIRMED_SOURCE -> CONFIRMED_SOURCE_DAYS;
        };
        Instant target = activityTime.plus(days, ChronoUnit.DAYS);
        if (retentionClass == RetentionClass.CONFIRMED_SOURCE && existingExpiry != null && existingExpiry.isAfter(target)) {
            return existingExpiry;
        }
        return target;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SourceDownload loadSourceForDownload(long sourceId, HttpServletRequest http) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        SourceRecord source = repository.findSourceRecord(collegeId, sourceId);
        if (source.storageKey() == null || source.bytesPurgedAt() != null || source.sourceStatus() == SourceStatus.PURGED) {
            throw new AppException("RESULT_SOURCE_BYTES_UNAVAILABLE",
                    "Private source bytes are not available for download.", HttpStatus.NOT_FOUND);
        }
        Resource resource = storage.loadAsResource(source.storageKey());
        tenant.recordAudit(AuditEventType.RESULT_SOURCE_DOWNLOADED, collegeId, http,
                Map.of("sourceId", sourceId, "sourceKind", source.sourceKind().name()));
        return new SourceDownload(resource, source.originalFilename(), source.mimeType());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public EvidenceHoldView manageHold(long sourceId, HoldCommand command, HttpServletRequest http) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        if (security.requireCurrentPrincipal().getRole() != Role.COLLEGE_OWNER) {
            throw new AppException("ACCESS_DENIED",
                    "Only College Owners may place or release material evidence holds.", HttpStatus.FORBIDDEN);
        }
        long actorId = security.requireCurrentUserId();
        repository.findSourceRecord(collegeId, sourceId);
        Instant now = now();

        if (command.action() == HoldAction.PLACE) {
            if (command.holdUntil() != null && !command.holdUntil().isAfter(now)) {
                throw new AppException("RESULT_HOLD_INVALID_EXPIRY",
                        "Hold expiry must be in the future.", HttpStatus.BAD_REQUEST);
            }
            long holdId = repository.insertHold(collegeId, sourceId, command.reason().trim(),
                    command.holdUntil(), actorId, now);
            EvidenceHoldView created = repository.findHold(collegeId, holdId);
            tenant.recordAudit(AuditEventType.RESULT_EVIDENCE_HOLD_PLACED, collegeId, http,
                    Map.of("sourceId", sourceId, "holdId", holdId));
            return created;
        }

        if (command.holdId() == null || command.expectedVersion() == null) {
            throw new AppException("RESULT_HOLD_RELEASE_FIELDS_REQUIRED",
                    "holdId and expectedVersion are required to release an evidence hold.", HttpStatus.BAD_REQUEST);
        }
        EvidenceHoldView existing = repository.findHold(collegeId, command.holdId());
        if (existing.sourceId() != sourceId) {
            throw new AppException("RESULT_STAGING_NOT_FOUND",
                    "Evidence hold not found for this source.", HttpStatus.NOT_FOUND);
        }
        if (!repository.releaseHold(collegeId, command.holdId(), command.expectedVersion(),
                actorId, now, command.reason().trim())) {
            throw new AppException("RESULT_HOLD_STALE",
                    "Evidence hold was modified or already released.", HttpStatus.CONFLICT);
        }
        EvidenceHoldView released = repository.findHold(collegeId, command.holdId());
        tenant.recordAudit(AuditEventType.RESULT_EVIDENCE_HOLD_RELEASED, collegeId, http,
                Map.of("sourceId", sourceId, "holdId", command.holdId()));
        return released;
    }

    public List<EvidenceHoldView> listHolds(long sourceId) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        repository.findSourceRecord(collegeId, sourceId);
        return repository.listHoldsForSource(collegeId, sourceId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RetentionCleanupResult runRetentionCleanup(Instant asOf, HttpServletRequest http) {
        if (!retentionCleanupEnabled) {
            return new RetentionCleanupResult(false, 0, 0, 0);
        }
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        Instant now = asOf != null ? asOf.truncatedTo(ChronoUnit.MICROS) : now();

        int skippedHeld = repository.countExpiredHeldSources(collegeId, now);
        List<SourceRecord> purgeable = repository.findExpiredPurgeableSources(collegeId, now, 100);
        int purged = 0;
        for (SourceRecord source : purgeable) {
            if (repository.markSourcePurged(collegeId, source.id(), source.version(), now)) {
                if (source.storageKey() != null) {
                    storage.delete(source.storageKey());
                }
                purged++;
            }
        }

        List<CandidateRow> expiredCandidates = repository.findExpiredCandidates(collegeId, now, 100);
        int expired = 0;
        for (CandidateRow candidate : expiredCandidates) {
            if (repository.markCandidateExpired(collegeId, candidate.id(), candidate.version(), now)) {
                expired++;
            }
        }

        tenant.recordAudit(AuditEventType.RESULT_RETENTION_CLEANUP_EXECUTED, collegeId, http,
                Map.of("purgedSources", purged, "expiredCandidates", expired, "skippedHeldSources", skippedHeld));
        return new RetentionCleanupResult(true, purged, expired, skippedHeld);
    }

    public record SourceDownload(Resource resource, String filename, String mimeType) {}

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
