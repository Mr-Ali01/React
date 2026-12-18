package com.acadlytic.modules.results.controller;

import com.acadlytic.modules.results.dto.ResultReferenceDtos.*;
import com.acadlytic.modules.results.service.ResultReferenceService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

import static com.acadlytic.modules.results.repository.ResultReferenceRepository.Resource.*;

@RestController
@RequestMapping("/api/v1/college/results")
@ConditionalOnProperty(name = "app.results.references.enabled", havingValue = "true")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
@Validated
public class CollegeResultReferenceController {
    private final ResultReferenceService service;

    public CollegeResultReferenceController(ResultReferenceService service) {
        this.service = service;
    }

    @GetMapping("/authorities")
    public Page listAuthority(@RequestParam(defaultValue = "0") @Min(0) int page,
                              @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.list(AUTHORITY, null, page, size);
    }

    @PostMapping("/authorities")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> createAuthority(@Valid @RequestBody Authority request, HttpServletRequest http) {
        return service.createAuthority(request, http);
    }

    @GetMapping("/regulations")
    public Page listRegulation(@RequestParam(defaultValue = "0") @Min(0) int page,
                              @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.list(REGULATION, null, page, size);
    }

    @PostMapping("/regulations")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> createRegulation(@Valid @RequestBody Regulation request, HttpServletRequest http) {
        return service.createRegulation(request, http);
    }

    @GetMapping("/authority-scopes")
    public Page listAuthorityScope(@RequestParam(defaultValue = "0") @Min(0) int page,
                              @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.list(AUTHORITY_SCOPE, null, page, size);
    }

    @PostMapping("/authority-scopes")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> createScope(@Valid @RequestBody AuthorityScope request, HttpServletRequest http) {
        return service.createScope(request, http);
    }

    @GetMapping("/external-identifiers")
    public Page listExternalIdentifier(@RequestParam(defaultValue = "0") @Min(0) int page,
                              @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.list(EXTERNAL_IDENTIFIER, null, page, size);
    }

    @PostMapping("/external-identifiers")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> createIdentifier(@Valid @RequestBody ExternalIdentifier request, HttpServletRequest http) {
        return service.createIdentifier(request, http);
    }

    @GetMapping("/subject-equivalences")
    public Page listSubjectEquivalence(@RequestParam(defaultValue = "0") @Min(0) int page,
                              @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.list(SUBJECT_EQUIVALENCE, null, page, size);
    }

    @PostMapping("/subject-equivalences")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> createEquivalence(@Valid @RequestBody SubjectEquivalence request, HttpServletRequest http) {
        return service.createEquivalence(request, http);
    }

    @GetMapping("/exam-contexts")
    public Page listExamContext(@RequestParam(defaultValue = "0") @Min(0) int page,
                              @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.list(EXAM_CONTEXT, null, page, size);
    }

    @PostMapping("/exam-contexts")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> createExam(@Valid @RequestBody ExamContext request, HttpServletRequest http) {
        return service.createExam(request, http);
    }

    @GetMapping("/exam-contexts/{id}/releases")
    public Page listReleases(@PathVariable @Positive long id, @RequestParam(defaultValue = "0") @Min(0) int page,
                             @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.list(PUBLICATION_RELEASE, id, page, size);
    }

    @PostMapping("/exam-contexts/{id}/releases")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> createRelease(@PathVariable @Positive long id,
                                              @Valid @RequestBody PublicationRelease request, HttpServletRequest http) {
        return service.createRelease(id, request, http);
    }

    @GetMapping("/enrollment-options")
    public Page enrollmentOptions(@RequestParam @Positive long examContextId,
                                  @RequestParam(required = false) @Size(max = 128) String search,
                                  @RequestParam(defaultValue = "0") @Min(0) int page,
                                  @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.enrollmentOptions(examContextId, search, page, size);
    }

    @PostMapping("/scope-resolution")
    public ScopeResolution resolve(@Valid @RequestBody ScopeRequest request) {
        return service.resolve(request);
    }
}
