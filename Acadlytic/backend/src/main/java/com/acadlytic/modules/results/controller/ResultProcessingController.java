package com.acadlytic.modules.results.controller;

import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.*;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReadinessQueueRowView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReadinessState;
import com.acadlytic.modules.results.service.ResultProcessingOrchestratorService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Module 9.5 — Result Processing Orchestration & Discrepancy Governance REST API.
 * Feature-gated off by default (app.results.processing.enabled=false) to preserve V23 compatibility.
 */
@RestController
@RequestMapping("/api/v1/college/results/processing")
@ConditionalOnProperty(name = "app.results.processing.enabled", havingValue = "true")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
@Validated
public class ResultProcessingController {

    private final ResultProcessingOrchestratorService service;

    public ResultProcessingController(ResultProcessingOrchestratorService service) {
        this.service = service;
    }

    @GetMapping("/dashboard")
    public ProcessingDashboardSummaryView dashboard() {
        return service.getDashboardSummary();
    }

    @GetMapping("/eligible-partitions")
    public Page<ReadinessQueueRowView> eligiblePartitions(
            @RequestParam(required = false) ReadinessState readinessState,
            @RequestParam(required = false) @Positive Long academicYearId,
            @RequestParam(required = false) @Positive Long courseId,
            @RequestParam(required = false) @Positive Long batchId,
            @RequestParam(required = false) @Positive Long semesterId,
            @RequestParam(required = false) @Positive Long examContextId,
            @RequestParam(required = false) @Positive Long publicationReleaseId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.listEligiblePartitions(
                readinessState, academicYearId, courseId, batchId, semesterId,
                examContextId, publicationReleaseId, search, page, size);
    }

    @PostMapping("/preview")
    public ProcessingPreviewResult preview(
            @Valid @RequestBody ProcessingPreviewCommand command,
            HttpServletRequest http) {
        return service.previewProcessing(command, http);
    }

    @PostMapping("/confirm")
    public ProcessingConfirmResult confirm(
            @Valid @RequestBody ProcessingConfirmCommand command,
            HttpServletRequest http) {
        return service.confirmProcessing(command, http);
    }

    @GetMapping("/requests")
    public Page<ProcessingRequestView> listRequests(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.listProcessingRequests(page, size);
    }

    @GetMapping("/requests/{requestId}")
    public ProcessingConfirmResult requestDetail(@PathVariable @Positive long requestId) {
        return service.getProcessingRequestDetail(requestId);
    }

    @PostMapping("/requests/{requestId}/retry-failed")
    public ProcessingConfirmResult retryFailed(
            @PathVariable @Positive long requestId,
            HttpServletRequest http) {
        return service.retryFailedRequest(requestId, http);
    }

    @GetMapping("/discrepancies/queue")
    public Page<DiscrepancyQueueRowView> discrepancyQueue(
            @RequestParam(required = false) DiscrepancyState discrepancyState,
            @RequestParam(required = false) @Positive Long courseId,
            @RequestParam(required = false) @Positive Long semesterId,
            @RequestParam(required = false) Boolean reviewableOnly,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.listDiscrepancyQueue(
                discrepancyState, courseId, semesterId, reviewableOnly, search, page, size);
    }

    @GetMapping("/discrepancies/{revisionId}")
    public DiscrepancyDetailView discrepancyDetail(@PathVariable @Positive long revisionId) {
        return service.getDiscrepancyDetail(revisionId);
    }

    @PostMapping("/discrepancies/review")
    public DiscrepancyReviewResult reviewDiscrepancy(
            @Valid @RequestBody DiscrepancyReviewCommand command,
            HttpServletRequest http) {
        return service.reviewDiscrepancy(command, http);
    }

    @GetMapping("/discrepancies")
    public List<DiscrepancyReviewView> listDiscrepancies(@RequestParam @Positive long revisionId) {
        return service.listDiscrepancyReviews(revisionId);
    }
}
