package com.acadlytic.modules.results.controller;

import com.acadlytic.common.response.ApiResponse;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;
import com.acadlytic.modules.results.service.ResultPolicyService;
import com.acadlytic.modules.results.service.ResultPolicyService.InvalidConfiguration;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/college/results")
@ConditionalOnProperty(name = "app.results.policies.enabled", havingValue = "true")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
@Validated
public class CollegeResultPolicyController {
    private final ResultPolicyService service;

    public CollegeResultPolicyController(ResultPolicyService service) {
        this.service = service;
    }

    @GetMapping("/setup-readiness")
    public Readiness readiness(@RequestParam(required = false) @Positive Long draftId) {
        return service.readiness(draftId);
    }

    @GetMapping("/policies")
    public Page<Policy> policies(@RequestParam(defaultValue = "0") @Min(0) int page,
                                 @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.policies(page, size);
    }

    @PostMapping("/policies")
    @ResponseStatus(HttpStatus.CREATED)
    public Policy createPolicy(@Valid @RequestBody NewPolicy request, HttpServletRequest http) {
        return service.createPolicy(request, http);
    }

    @GetMapping("/policies/{id}/versions")
    public Page<Version> versions(@PathVariable @Positive long id, @RequestParam(defaultValue = "0") @Min(0) int page,
                                   @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.versions(id, page, size);
    }

    @PostMapping("/policies/{id}/drafts")
    @ResponseStatus(HttpStatus.CREATED)
    public Draft createDraft(@PathVariable @Positive long id, @Valid @RequestBody(required = false) NewDraft request,
                             HttpServletRequest http) {
        return service.createDraft(id, request, http);
    }

    @GetMapping("/policy-drafts/{id}")
    public Draft draft(@PathVariable @Positive long id) {
        return service.draft(id);
    }

    @PatchMapping("/policy-drafts/{id}")
    public Draft update(@PathVariable @Positive long id, @Valid @RequestBody DraftPatch request,
                        HttpServletRequest http) {
        return service.updateDraft(id, request, http);
    }

    @PostMapping("/policy-drafts/{id}/validate")
    public Validation validate(@PathVariable @Positive long id) {
        return service.validate(id);
    }

    @ExceptionHandler(InvalidConfiguration.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> invalid(InvalidConfiguration ex) {
        return ApiResponse.errorWithCode(ex.getErrorCode(), ex.getMessage(), ex.issues());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> invalidFields(MethodArgumentNotValidException ex) {
        List<Issue> issues = ex.getBindingResult().getFieldErrors().stream().map(error ->
                new Issue(error.getField(), "INVALID_FIELD", error.getDefaultMessage())).toList();
        return ApiResponse.errorWithCode("RESULT_POLICY_INVALID_CONFIGURATION",
                "Correct the policy configuration fields.", issues);
    }

}
