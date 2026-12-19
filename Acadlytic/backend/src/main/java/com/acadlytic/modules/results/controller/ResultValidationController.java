package com.acadlytic.modules.results.controller;

import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
import com.acadlytic.modules.results.dto.ResultValidationDtos.BulkCorrectionConfirmCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.BulkCorrectionConfirmResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.BulkCorrectionPreviewCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.BulkCorrectionPreviewResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.DiscoveryResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.IndividualCorrectionCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.IndividualCorrectionResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.PartitionValidationHistoryView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReadinessDetailView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReadinessQueueRowView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReadinessState;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReimportReconcileConfirmCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReimportReconcileConfirmResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReimportReconcilePreviewCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReimportReconcilePreviewResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.RevalidateCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.RevalidateResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationDashboardSummaryView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationIssueDetailView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationIssueSeverity;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationOutboxStatus;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationOutboxView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.WarningAckCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.WarningAckResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.WarningRevokeCommand;
import com.acadlytic.modules.results.service.ResultBulkCorrectionService;
import com.acadlytic.modules.results.service.ResultCorrectionAndIssueService;
import com.acadlytic.modules.results.service.ResultReadinessService;
import com.acadlytic.modules.results.service.ResultReimportReconciliationService;
import com.acadlytic.modules.results.service.ResultValidationOrchestrator;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Module 8.4: Validation Issue Management, Individual Correction Overlays,
 * and Policy-Defined Warning Acknowledgment/Revocation REST API.
 */
@RestController
@RequestMapping("/api/v1/college/results")
@ConditionalOnProperty(name = "app.results.validation.enabled", havingValue = "true")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
@Validated
public class ResultValidationController {

    private final ResultCorrectionAndIssueService service;
    private final ResultBulkCorrectionService bulkService;
    private final ResultReimportReconciliationService reimportService;
    private final ResultReadinessService readinessService;
    private final ResultValidationOrchestrator orchestrator;

    public ResultValidationController(
            ResultCorrectionAndIssueService service,
            ResultBulkCorrectionService bulkService,
            ResultReimportReconciliationService reimportService,
            ResultReadinessService readinessService,
            ResultValidationOrchestrator orchestrator) {
        this.service = service;
        this.bulkService = bulkService;
        this.reimportService = reimportService;
        this.readinessService = readinessService;
        this.orchestrator = orchestrator;
    }

    @GetMapping("/validation/issues")
    public Page<ValidationIssueDetailView> listIssues(
            @RequestParam(required = false) @Positive Long candidateId,
            @RequestParam(required = false) String partitionKey,
            @RequestParam(required = false) ValidationIssueSeverity severity,
            @RequestParam(required = false) String issueCode,
            @RequestParam(defaultValue = "false") boolean currentOnly,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.listValidationIssues(candidateId, partitionKey, severity, issueCode, currentOnly, page, size);
    }

    @GetMapping("/candidates/{id}/partitions/{partitionKey}/validation-history")
    public PartitionValidationHistoryView getPartitionHistory(
            @PathVariable @Positive long id,
            @PathVariable @NotBlank String partitionKey) {
        return service.getPartitionHistory(id, partitionKey);
    }

    @PostMapping("/candidates/{id}/corrections")
    public IndividualCorrectionResult applyIndividualCorrection(
            @PathVariable @Positive long id,
            @Valid @RequestBody IndividualCorrectionCommand command,
            HttpServletRequest http) {
        return service.applyIndividualCorrection(id, command, http);
    }

    @PostMapping("/candidates/{id}/warning-acknowledgments")
    public WarningAckResult acknowledgeWarning(
            @PathVariable @Positive long id,
            @Valid @RequestBody WarningAckCommand command,
            HttpServletRequest http) {
        return service.acknowledgeWarning(id, command, http);
    }

    @PostMapping("/candidates/{id}/warning-acknowledgments/{ackId}/revoke")
    public WarningAckResult revokeWarningAcknowledgment(
            @PathVariable @Positive long id,
            @PathVariable @Positive long ackId,
            @Valid @RequestBody WarningRevokeCommand command,
            HttpServletRequest http) {
        return service.revokeWarningAcknowledgment(id, ackId, command, http);
    }

    @PostMapping("/validation/bulk-corrections/previews")
    public BulkCorrectionPreviewResult previewBulkCorrections(
            @Valid @RequestBody BulkCorrectionPreviewCommand command) {
        return bulkService.previewBulkCorrections(command);
    }

    @PostMapping("/validation/bulk-corrections/confirmations")
    public BulkCorrectionConfirmResult confirmBulkCorrections(
            @Valid @RequestBody BulkCorrectionConfirmCommand command,
            HttpServletRequest http) {
        return bulkService.confirmBulkCorrections(command, http);
    }

    @PostMapping("/validation/reimports/previews")
    public ReimportReconcilePreviewResult previewReimportReconciliation(
            @Valid @RequestBody ReimportReconcilePreviewCommand command) {
        return reimportService.previewReimportReconciliation(command);
    }

    @PostMapping("/validation/reimports/confirmations")
    public ReimportReconcileConfirmResult confirmReimportReconciliation(
            @Valid @RequestBody ReimportReconcileConfirmCommand command,
            HttpServletRequest http) {
        return reimportService.confirmReimportReconciliation(command, http);
    }

    @GetMapping("/candidates/{id}/partitions/{partitionKey}/readiness")
    public ReadinessDetailView getReadiness(
            @PathVariable @Positive long id,
            @PathVariable @NotBlank String partitionKey) {
        return readinessService.getReadinessDetail(id, partitionKey);
    }

    @PostMapping("/candidates/{id}/partitions/{partitionKey}/revalidate")
    public RevalidateResult requestRevalidation(
            @PathVariable @Positive long id,
            @PathVariable @NotBlank String partitionKey,
            @Valid @RequestBody RevalidateCommand command) {
        return orchestrator.requestManualRevalidation(id, partitionKey, command);
    }

    @GetMapping("/validation/summary")
    public ValidationDashboardSummaryView getValidationSummary() {
        return readinessService.getDashboardSummary();
    }

    @GetMapping("/validation/readiness")
    public Page<ReadinessQueueRowView> listReadinessQueue(
            @RequestParam(required = false) ReadinessState readinessState,
            @RequestParam(required = false) @Positive Long candidateId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return readinessService.listReadinessQueue(readinessState, candidateId, search, page, size);
    }

    @GetMapping("/validation/outbox")
    public Page<ValidationOutboxView> listValidationOutbox(
            @RequestParam(required = false) ValidationOutboxStatus status,
            @RequestParam(required = false) @Positive Long candidateId,
            @RequestParam(required = false) String partitionKey,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return orchestrator.listOutbox(status, candidateId, partitionKey, page, size);
    }

    @PostMapping("/validation/outbox/{outboxId}/retry")
    public ValidationOutboxView retryFailedOutbox(
            @PathVariable @Positive long outboxId) {
        return orchestrator.retryFailedOutbox(outboxId);
    }

    @PostMapping("/validation/discover-unvalidated")
    public DiscoveryResult discoverUnvalidated(
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        return orchestrator.discoverAndEnqueueUnvalidated(limit);
    }
}
