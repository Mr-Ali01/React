package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.results.dto.ResultImportDtos.*;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
import com.acadlytic.modules.results.importing.ResultSpreadsheetParser;
import com.acadlytic.modules.results.repository.ResultImportRepository;
import com.acadlytic.security.SecurityContextService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class ResultMappingService {
    private static final Set<MappingTarget> IDENTIFIER_TARGETS = Set.of(
            MappingTarget.STUDENT_ID, MappingTarget.HALL_TICKET, MappingTarget.EXTERNAL_IDENTIFIER);
    private static final Set<MappingTarget> VALUE_TARGETS = Set.of(
            MappingTarget.MARKS, MappingTarget.GRADE, MappingTarget.GRADE_POINTS,
            MappingTarget.AGGREGATE_METRIC, MappingTarget.ACADEMIC_OUTCOME, MappingTarget.EXCEPTIONAL_STATUS);

    private final ResultImportRepository repository;
    private final AcademicTenantSupport tenant;
    private final SecurityContextService security;

    public ResultMappingService(ResultImportRepository repository, AcademicTenantSupport tenant,
                                SecurityContextService security) {
        this.repository = repository;
        this.tenant = tenant;
        this.security = security;
    }

    public record HeaderReconciliation(
            Map<Integer, ColumnMapping> resolvedColumns,
            List<String> missingMappedHeaders,
            List<String> unmappedFileHeaders,
            boolean headerSignatureMismatch) {}

    public Page<ProfileSummary> listProfiles(ProfileStatus status, int page, int size) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        return repository.listProfiles(collegeId, status, page, size);
    }

    public ProfileDetail getProfile(long profileId) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        ProfileSummary profile = repository.findProfile(collegeId, profileId);
        ProfileVersionView latest = repository.findProfileVersion(collegeId, profileId, profile.currentVersion());
        return new ProfileDetail(profile, latest);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ProfileDetail createProfile(ProfileCreateCommand command, HttpServletRequest http) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        long actorId = security.requireCurrentUserId();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);

        validateConfig(command.config());
        String code = command.code().trim().toUpperCase(Locale.ROOT);
        String name = command.name().trim();
        String normalizedName = name.toLowerCase(Locale.ROOT);
        String headerSig = computeHeaderSignature(command.headerPaths());
        String mappingDigest = computeMappingDigest(command.config());

        try {
            long profileId = repository.insertProfile(collegeId, code, normalizedName, name,
                    command.layoutKind(), command.fileFormat(), command.courseId(),
                    command.authorityScopeId(), actorId, now);
            repository.insertProfileVersion(collegeId, profileId, 1, headerSig, mappingDigest,
                    command.config(), actorId, now);
            tenant.recordAudit(AuditEventType.RESULT_MAPPING_PROFILE_CREATED, collegeId, http,
                    Map.of("profileId", profileId, "code", code, "version", 1));
            return getProfile(profileId);
        } catch (DuplicateKeyException ex) {
            throw new AppException("RESULT_MAPPING_PROFILE_DUPLICATE",
                    "A mapping profile with that code or name already exists.", HttpStatus.CONFLICT);
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ProfileDetail createProfileVersion(long profileId, ProfileVersionCommand command, HttpServletRequest http) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        long actorId = security.requireCurrentUserId();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);

        validateConfig(command.config());
        ProfileSummary profile = repository.findProfile(collegeId, profileId);
        if (profile.status() == ProfileStatus.ARCHIVED) {
            throw new AppException("RESULT_MAPPING_PROFILE_ARCHIVED",
                    "Archived mapping profiles cannot be modified.", HttpStatus.CONFLICT);
        }
        int nextVersion = profile.currentVersion() + 1;
        if (!repository.bumpProfileVersion(collegeId, profileId, command.expectedVersion(), nextVersion, now)) {
            throw new AppException("RESULT_MAPPING_PROFILE_STALE",
                    "Mapping profile was modified concurrently; reload before saving.", HttpStatus.CONFLICT);
        }
        String headerSig = computeHeaderSignature(command.headerPaths());
        String mappingDigest = computeMappingDigest(command.config());
        repository.insertProfileVersion(collegeId, profileId, nextVersion, headerSig, mappingDigest,
                command.config(), actorId, now);
        tenant.recordAudit(AuditEventType.RESULT_MAPPING_PROFILE_VERSIONED, collegeId, http,
                Map.of("profileId", profileId, "version", nextVersion));
        return getProfile(profileId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ProfileSummary archiveProfile(long profileId, long expectedVersion, HttpServletRequest http) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        repository.findProfile(collegeId, profileId);
        if (!repository.archiveProfile(collegeId, profileId, expectedVersion, now)) {
            throw new AppException("RESULT_MAPPING_PROFILE_STALE",
                    "Mapping profile was modified concurrently or already archived.", HttpStatus.CONFLICT);
        }
        tenant.recordAudit(AuditEventType.RESULT_MAPPING_PROFILE_ARCHIVED, collegeId, http,
                Map.of("profileId", profileId));
        return repository.findProfile(collegeId, profileId);
    }

    public void validateConfig(MappingConfig config) {
        if (config.columns().isEmpty()) {
            throw new AppException("RESULT_MAPPING_EMPTY",
                    "At least one column mapping is required.", HttpStatus.BAD_REQUEST);
        }
        boolean hasIdentifier = false;
        boolean hasValue = false;
        boolean hasSubject = false;
        Set<String> seenTargets = new HashSet<>();

        for (ColumnMapping col : config.columns()) {
            if (col.target() == MappingTarget.IGNORE) {
                continue;
            }
            if (IDENTIFIER_TARGETS.contains(col.target())) {
                hasIdentifier = true;
            }
            if (VALUE_TARGETS.contains(col.target())) {
                hasValue = true;
            }
            if (col.target() == MappingTarget.SUBJECT_CODE || (col.subjectCode() != null && !col.subjectCode().isBlank())) {
                hasSubject = true;
            }
            String collisionKey = col.target().name() + "|"
                    + (col.subjectCode() == null ? "" : col.subjectCode().trim().toUpperCase(Locale.ROOT)) + "|"
                    + (col.componentCode() == null ? "" : col.componentCode().trim().toUpperCase(Locale.ROOT)) + "|"
                    + (col.metricCode() == null ? "" : col.metricCode().name());
            if (!seenTargets.add(collisionKey)) {
                throw new AppException("RESULT_MAPPING_COLLISION",
                        "Duplicate mapping target detected for " + collisionKey + ".", HttpStatus.BAD_REQUEST);
            }
        }
        if (!hasIdentifier) {
            throw new AppException("RESULT_MAPPING_IDENTIFIER_REQUIRED",
                    "Mapping must include at least one Student/Hall Ticket/External Identifier column.",
                    HttpStatus.BAD_REQUEST);
        }
        if (!hasValue) {
            throw new AppException("RESULT_MAPPING_VALUE_REQUIRED",
                    "Mapping must include at least one marks, grade, aggregate, outcome, or status column.",
                    HttpStatus.BAD_REQUEST);
        }
        if (config.layoutKind() == LayoutKind.WIDE && !hasSubject) {
            boolean onlyAggregate = config.columns().stream()
                    .filter(c -> c.target() != MappingTarget.IGNORE && !IDENTIFIER_TARGETS.contains(c.target()))
                    .allMatch(c -> c.target() == MappingTarget.AGGREGATE_METRIC);
            if (!onlyAggregate) {
                throw new AppException("RESULT_MAPPING_WIDE_SUBJECT_REQUIRED",
                        "Wide-format subject/component mappings require subjectCode.", HttpStatus.BAD_REQUEST);
            }
        }
    }

    public HeaderReconciliation reconcileHeaders(MappingConfig config, List<String> actualHeaderPaths,
                                                 String expectedHeaderSignature) {
        Map<String, List<Integer>> headerToIndices = new LinkedHashMap<>();
        for (int i = 0; i < actualHeaderPaths.size(); i++) {
            String normalized = normalizeHeader(actualHeaderPaths.get(i));
            headerToIndices.computeIfAbsent(normalized, k -> new ArrayList<>()).add(i);
        }

        Map<Integer, ColumnMapping> resolved = new LinkedHashMap<>();
        List<String> missingMapped = new ArrayList<>();
        Set<Integer> mappedIndices = new HashSet<>();

        for (ColumnMapping col : config.columns()) {
            Integer targetIdx = null;
            if (col.columnIndex() != null && col.columnIndex() >= 0 && col.columnIndex() < actualHeaderPaths.size()) {
                String actualAtIdx = normalizeHeader(actualHeaderPaths.get(col.columnIndex()));
                if (actualAtIdx.equals(normalizeHeader(col.headerPath()))) {
                    targetIdx = col.columnIndex();
                }
            }
            if (targetIdx == null) {
                List<Integer> matches = headerToIndices.get(normalizeHeader(col.headerPath()));
                if (matches != null && !matches.isEmpty()) {
                    for (Integer idx : matches) {
                        if (!mappedIndices.contains(idx)) {
                            targetIdx = idx;
                            break;
                        }
                    }
                }
            }
            if (targetIdx == null) {
                if (col.target() != MappingTarget.IGNORE) {
                    missingMapped.add(col.headerPath());
                }
            } else {
                mappedIndices.add(targetIdx);
                resolved.put(targetIdx, col);
            }
        }

        List<String> unmapped = new ArrayList<>();
        for (int i = 0; i < actualHeaderPaths.size(); i++) {
            if (!mappedIndices.contains(i) && !actualHeaderPaths.get(i).isBlank()) {
                unmapped.add(actualHeaderPaths.get(i));
            }
        }

        boolean sigMismatch = expectedHeaderSignature != null
                && !expectedHeaderSignature.equals(computeHeaderSignature(actualHeaderPaths));
        return new HeaderReconciliation(resolved, missingMapped, unmapped, sigMismatch);
    }

    public String computeHeaderSignature(List<String> headerPaths) {
        List<String> normalized = headerPaths == null
                ? List.of()
                : headerPaths.stream().map(ResultMappingService::normalizeHeader).toList();
        return ResultSpreadsheetParser.sha256Hex(repository.encode(normalized).getBytes(StandardCharsets.UTF_8));
    }

    public String computeMappingDigest(MappingConfig config) {
        return ResultSpreadsheetParser.sha256Hex(repository.encode(config).getBytes(StandardCharsets.UTF_8));
    }

    private static String normalizeHeader(String raw) {
        return raw == null ? "" : raw.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
