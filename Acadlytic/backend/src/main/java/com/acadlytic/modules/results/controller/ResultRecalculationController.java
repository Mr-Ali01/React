package com.acadlytic.modules.results.controller;

import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.RecalculationRunView;
import com.acadlytic.modules.results.dto.ResultRecalculationDtos.*;
import com.acadlytic.modules.results.service.ResultRecalculationService;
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
 * Module 9.6 — Owner-Authorized Historical Recalculation & Policy Impact REST API.
 * Feature-gated off by default (app.results.processing.enabled=false) to preserve V23 compatibility.
 */
@RestController
@RequestMapping("/api/v1/college/results/recalculation")
@ConditionalOnProperty(name = "app.results.processing.enabled", havingValue = "true")
@Validated
public class ResultRecalculationController {

    private final ResultRecalculationService service;

    public ResultRecalculationController(ResultRecalculationService service) {
        this.service = service;
    }

    @GetMapping("/intents")
    @PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
    public List<RecalculationIntentView> listIntents() {
        return service.listDeferredIntents();
    }

    @GetMapping("/runs")
    @PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
    public Page<RecalculationRunView> listRuns(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.listRuns(page, size);
    }

    @GetMapping("/runs/{runId}")
    @PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
    public RecalculationRunDetailView runDetail(@PathVariable @Positive long runId) {
        return service.getRunDetail(runId);
    }

    @PostMapping("/preview")
    @PreAuthorize("hasRole('COLLEGE_OWNER')")
    public RecalculationPreviewResult preview(
            @Valid @RequestBody RecalculationPreviewCommand command,
            HttpServletRequest http) {
        return service.previewRecalculation(command, http);
    }

    @PostMapping("/confirm")
    @PreAuthorize("hasRole('COLLEGE_OWNER')")
    public RecalculationRunResult confirm(
            @Valid @RequestBody RecalculationConfirmCommand command,
            HttpServletRequest http) {
        return service.confirmRecalculation(command, http);
    }
}
