package com.acadlytic.modules.results.controller;

import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
import com.acadlytic.modules.results.dto.ResultStagingDtos.*;
import com.acadlytic.modules.results.service.ResultRetentionService;
import com.acadlytic.modules.results.service.ResultRetentionService.SourceDownload;
import com.acadlytic.modules.results.service.ResultStagingService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/v1/college/results")
@ConditionalOnProperty(name = "app.results.staging.enabled", havingValue = "true")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
@Validated
public class ResultCandidateController {
    private final ResultStagingService staging;
    private final ResultRetentionService retention;

    public ResultCandidateController(ResultStagingService staging, ResultRetentionService retention) {
        this.staging = staging;
        this.retention = retention;
    }

    @GetMapping("/candidates")
    public Page<CandidateSummary> listCandidates(
            @RequestParam(required = false) CandidateState state,
            @RequestParam(required = false) @Positive Long sourceId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return staging.listCandidates(state, sourceId, page, size);
    }

    @GetMapping("/candidates/{id}")
    public CandidateDetail getCandidate(@PathVariable @Positive long id) {
        return staging.getCandidate(id);
    }

    @GetMapping("/candidates/{id}/issues")
    public List<IssueView> getCandidateIssues(@PathVariable @Positive long id) {
        return staging.getCandidateIssues(id);
    }

    @GetMapping("/candidates/{id}/receipts")
    public List<ConfirmationReceiptView> getCandidateReceipts(@PathVariable @Positive long id) {
        return staging.getCandidateReceipts(id);
    }

    @PostMapping("/candidates/{id}/confirmations")
    public ConfirmationReceiptView confirmCandidate(
            @PathVariable @Positive long id,
            @Valid @RequestBody ConfirmCommand command,
            HttpServletRequest http) {
        return staging.confirmCandidate(id, command, http);
    }

    @GetMapping("/sources/{id}/download")
    public ResponseEntity<Resource> downloadSource(@PathVariable @Positive long id, HttpServletRequest http) {
        SourceDownload download = retention.loadSourceForDownload(id, http);
        String safeName = download.filename() != null && !download.filename().isBlank()
                ? download.filename().replaceAll("[\\r\\n\\\\/]", "_")
                : "result-source-" + id + ".bin";
        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
        if (download.mimeType() != null && !download.mimeType().isBlank()) {
            try {
                mediaType = MediaType.parseMediaType(download.mimeType());
            } catch (IllegalArgumentException ignored) {
                mediaType = MediaType.APPLICATION_OCTET_STREAM;
            }
        }
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(safeName, StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(mediaType)
                .body(download.resource());
    }

    @PostMapping("/sources/{id}/holds")
    @PreAuthorize("hasRole('COLLEGE_OWNER')")
    public EvidenceHoldView manageHold(
            @PathVariable @Positive long id,
            @Valid @RequestBody HoldCommand command,
            HttpServletRequest http) {
        return retention.manageHold(id, command, http);
    }
}
