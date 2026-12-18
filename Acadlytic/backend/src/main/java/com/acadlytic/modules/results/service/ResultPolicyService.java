package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;
import com.acadlytic.modules.results.repository.ResultPolicyRepository;
import com.acadlytic.modules.results.repository.ResultGovernanceRepository;
import com.acadlytic.modules.results.repository.ResultReferenceRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class ResultPolicyService {
    private final ResultPolicyRepository policies;
    private final ResultReferenceRepository references;
    private final AcademicTenantSupport tenant;
    private final PolicyRuleValidator validator;
    private final ResultGovernanceRepository governance;
    private final boolean governanceEnabled;

    public ResultPolicyService(ResultPolicyRepository policies, ResultReferenceRepository references,
                               AcademicTenantSupport tenant, PolicyRuleValidator validator,
                               ResultGovernanceRepository governance,
                               @Value("${app.results.governance.enabled:false}") boolean governanceEnabled) {
        this.policies = policies;
        this.references = references;
        this.tenant = tenant;
        this.validator = validator;
        this.governance = governance;
        this.governanceEnabled = governanceEnabled;
    }

    public Page<Policy> policies(int page, int size) {
        return policies.policies(tenant.requireEligibleCollegeForRead().getId(), page, size);
    }

    public Page<Version> versions(long policyId, int page, int size) {
        long college = tenant.requireEligibleCollegeForRead().getId();
        policies.policy(college, policyId);
        return policies.versions(college, policyId, page, size);
    }

    public Readiness readiness(Long draftId) {
        long college = tenant.requireEligibleCollegeForRead().getId();
        if (draftId == null) {
            if (governanceEnabled && governance.global(college) != null) {
                return new Readiness(false, "ACTIVE_GLOBAL_DEFAULT", null);
            }
            return new Readiness(false, policies.policies(college, 0, 1).totalElements() == 0
                    ? "SETUP_REQUIRED" : "POLICY_ASSIGNMENT_REQUIRED", null);
        }
        Draft draft = load(college, requireDraft(policies.version(college, draftId)));
        String status = switch (draft.validation().disposition()) {
            case SUPPORTED -> "POLICY_ASSIGNMENT_REQUIRED";
            case UNSUPPORTED_OPERATION -> "UNSUPPORTED_OPERATION";
            default -> "INCOMPLETE_CONFIGURATION";
        };
        return new Readiness(false, status, draft);
    }

    public Draft draft(long id) {
        long college = tenant.requireEligibleCollegeForRead().getId();
        return load(college, requireDraft(policies.version(college, id)));
    }

    public Validation validate(long id) {
        return draft(id).validation();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Policy createPolicy(NewPolicy request, HttpServletRequest http) {
        long college = tenant.requireLockedEligibleCollege().getId();
        String code = PolicyRuleValidator.normalize(request.code());
        if (code.isEmpty() || code.length() > 64) {
            throw new InvalidConfiguration(List.of(new Issue("code", "INVALID_CONFIGURATION", "Invalid normalized code.")));
        }
        try {
            Policy policy = policies.createPolicy(college, code, request.name().trim());
            tenant.recordAudit(AuditEventType.RESULT_POLICY_CREATED, college, http, Map.of("policyId", policy.id()));
            return policy;
        } catch (DuplicateKeyException ex) {
            throw new AppException("RESULT_POLICY_DUPLICATE", "That normalized policy code already exists.",
                    HttpStatus.CONFLICT);
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Draft createDraft(long policyId, NewDraft request, HttpServletRequest http) {
        long college = tenant.requireLockedEligibleCollege().getId();
        policies.policy(college, policyId);
        Long sourceId = request == null ? null : request.sourceVersionId();
        Version source = sourceId == null ? null : policies.version(college, sourceId);
        if (source == null && request != null && request.sourceExpectedVersion() != null) {
            throw new InvalidConfiguration(List.of(new Issue("sourceVersionId", "INVALID_CONFIGURATION",
                    "Select the source before supplying its expected version.")));
        }
        if (source != null && (source.state().equals("DRAFT") || request.sourceExpectedVersion() != null)
                && !java.util.Objects.equals(source.version(), request.sourceExpectedVersion())) {
            throw stale();
        }
        Version created = policies.createDraft(college, policyId, source);
        if (source != null) {
            policies.replaceConfiguration(college, created.id(), policies.configuration(college, sourceId));
            policies.replaceDisplay(college, created.id(), policies.display(college, sourceId));
        }
        tenant.recordAudit(AuditEventType.RESULT_POLICY_DRAFT_CREATED, college, http,
                Map.of("policyId", policyId, "draftId", created.id(), "revision", created.revision()));
        return load(college, created);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Draft updateDraft(long id, DraftPatch patch, HttpServletRequest http) {
        long college = tenant.requireLockedEligibleCollege().getId();
        Version current = requireDraft(policies.version(college, id));
        if (current.version() != patch.expectedVersion()) {
            throw stale();
        }
        boolean updateAcademic = patch.configuration() != null;
        boolean updateDisplay = patch.displayPreferences() != null;
        if (!updateAcademic && !updateDisplay) {
            throw new InvalidConfiguration(List.of(new Issue("configuration", "INVALID_CONFIGURATION",
                    "Supply academic configuration or display preferences.")));
        }
        Configuration candidate = updateAcademic ? patch.configuration() : policies.configuration(college, id);
        List<DisplayPreference> display = updateDisplay ? patch.displayPreferences() : policies.display(college, id);
        if (updateAcademic) {
            verifyAuthority(college, candidate);
        }
        Validation validation = validator.validate(candidate, display);
        List<Issue> invalid = validation.issues().stream().filter(issue -> issue.code().equals("INVALID_CONFIGURATION"))
                .toList();
        if (!invalid.isEmpty()) {
            throw new InvalidConfiguration(invalid);
        }
        if (!policies.advanceDraft(college, id, patch.expectedVersion())) {
            throw stale();
        }
        if (updateAcademic) {
            policies.replaceConfiguration(college, id, candidate);
        }
        if (updateAcademic || updateDisplay) {
            policies.replaceDisplay(college, id, display);
        }
        tenant.recordAudit(AuditEventType.RESULT_POLICY_DRAFT_UPDATED, college, http,
                Map.of("draftId", id, "version", current.version() + 1, "displayOnly", !updateAcademic));
        return load(college, policies.version(college, id));
    }

    private void verifyAuthority(long college, Configuration configuration) {
        if (configuration.authorityId() != null) {
            references.require("result_authority", college, configuration.authorityId());
        }
        if (configuration.regulationId() != null) {
            Map<String, Object> regulation = references.require("result_regulation", college, configuration.regulationId());
            if (!regulation.get("authority_id").equals(configuration.authorityId())) {
                throw new InvalidConfiguration(List.of(new Issue("regulationId", "INVALID_CONFIGURATION",
                        "The regulation must belong to the selected authority.")));
            }
        }
    }

    private Draft load(long college, Version version) {
        Configuration configuration = policies.configuration(college, version.id());
        List<DisplayPreference> display = policies.display(college, version.id());
        return new Draft(version, configuration, display, validator.validate(configuration, display));
    }

    private static Version requireDraft(Version version) {
        if (!"DRAFT".equals(version.state())) {
            throw new AppException("RESULT_POLICY_VERSION_SEALED", "Sealed versions are immutable.", HttpStatus.CONFLICT);
        }
        return version;
    }

    private static AppException stale() {
        return new AppException("RESULT_POLICY_STALE_DRAFT", "Reload the draft before applying changes.",
                HttpStatus.CONFLICT);
    }

    public static final class InvalidConfiguration extends AppException {
        private final List<Issue> issues;

        public InvalidConfiguration(List<Issue> issues) {
            super("RESULT_POLICY_INVALID_CONFIGURATION", "Correct the policy configuration fields.", HttpStatus.BAD_REQUEST);
            this.issues = List.copyOf(issues);
        }

        public List<Issue> issues() {
            return issues;
        }
    }
}
