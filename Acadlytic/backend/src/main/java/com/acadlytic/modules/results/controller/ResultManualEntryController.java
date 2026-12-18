package com.acadlytic.modules.results.controller;

import com.acadlytic.modules.results.dto.ResultManualEntryDtos.*;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
import com.acadlytic.modules.results.dto.ResultStagingDtos.CandidateState;
import com.acadlytic.modules.results.dto.ResultStagingDtos.CandidateSummary;
import com.acadlytic.modules.results.service.ResultManualEntryService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/college/results")
@ConditionalOnProperty(name = "app.results.manual.enabled", havingValue = "true")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
@Validated
public class ResultManualEntryController {
    private final ResultManualEntryService service;

    public ResultManualEntryController(ResultManualEntryService service) {
        this.service = service;
    }

    @GetMapping("/manual-entry/students")
    public Page<StudentEnrollmentOption> lookupStudents(
            @RequestParam(required = false) @Size(max = 128) String search,
            @RequestParam(required = false) @Positive Long examContextId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.lookupStudentEnrollments(search, examContextId, page, size);
    }

    @GetMapping("/manual-entry/field-plan")
    public ManualFieldPlan fieldPlan(
            @RequestParam @Positive long enrollmentId,
            @RequestParam @Positive long examContextId,
            @RequestParam(required = false) @Positive Long publicationReleaseId) {
        return service.buildFieldPlan(enrollmentId, examContextId, publicationReleaseId);
    }

    @GetMapping("/manual-drafts")
    public Page<CandidateSummary> listDrafts(
            @RequestParam(required = false) CandidateState state,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.listDrafts(state, page, size);
    }

    @PostMapping("/manual-drafts")
    @ResponseStatus(HttpStatus.CREATED)
    public ManualDraftResumeView createDraft(
            @Valid @RequestBody ManualDraftCreateCommand command,
            HttpServletRequest http) {
        return service.createDraft(command, http);
    }

    @GetMapping("/manual-drafts/{id}")
    public ManualDraftResumeView resumeDraft(@PathVariable @Positive long id) {
        return service.resumeDraft(id);
    }

    @PatchMapping("/manual-drafts/{id}")
    public ManualDraftResumeView updateDraft(
            @PathVariable @Positive long id,
            @Valid @RequestBody ManualDraftUpdateCommand command,
            HttpServletRequest http) {
        return service.updateDraft(id, command, http);
    }

    @PostMapping("/manual-drafts/{id}/previews")
    public ManualDraftResumeView previewDraft(
            @PathVariable @Positive long id,
            @Valid @RequestBody ManualDraftPreviewCommand command,
            HttpServletRequest http) {
        return service.previewDraft(id, command, http);
    }

    @DeleteMapping("/manual-drafts/{id}")
    public CandidateSummary discardDraft(
            @PathVariable @Positive long id,
            @RequestParam @PositiveOrZero long expectedVersion,
            HttpServletRequest http) {
        return service.discardDraft(id, expectedVersion, http);
    }
}
