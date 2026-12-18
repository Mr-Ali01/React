package com.acadlytic.modules.results.controller;

import com.acadlytic.modules.results.dto.ResultImportDtos.*;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
import com.acadlytic.modules.results.service.ResultImportService;
import com.acadlytic.modules.results.service.ResultMappingService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/v1/college/results")
@ConditionalOnProperty(name = "app.results.import.enabled", havingValue = "true")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
@Validated
public class ResultImportController {
    private final ResultImportService imports;
    private final ResultMappingService mappings;

    public ResultImportController(ResultImportService imports, ResultMappingService mappings) {
        this.imports = imports;
        this.mappings = mappings;
    }

    @GetMapping("/imports/template")
    public ResponseEntity<byte[]> template() {
        byte[] csv = imports.generateTemplateCsv();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("result-import-template.csv", StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }

    @GetMapping("/imports")
    public Page<ImportJobSummary> listJobs(
            @RequestParam(required = false) JobStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return imports.listJobs(status, page, size);
    }

    @GetMapping("/imports/{id}")
    public ImportJobDetail getJob(@PathVariable @Positive long id) {
        return imports.getJob(id);
    }

    @PostMapping(value = "/imports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ImportJobDetail upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) @Positive Long previousJobId,
            HttpServletRequest http) {
        return imports.upload(file, previousJobId, http);
    }

    @PostMapping("/imports/{id}/previews")
    public ImportPreviewSummary preview(
            @PathVariable @Positive long id,
            @Valid @RequestBody PreviewCommand command,
            HttpServletRequest http) {
        return imports.generatePreview(id, command, http);
    }

    @PostMapping("/imports/{id}/confirmations")
    public ImportConfirmationResult confirm(
            @PathVariable @Positive long id,
            @Valid @RequestBody ImportConfirmCommand command,
            HttpServletRequest http) {
        return imports.confirmImport(id, command, http);
    }

    @PostMapping("/imports/{id}/discard")
    public ImportJobSummary discard(
            @PathVariable @Positive long id,
            @RequestParam @PositiveOrZero long expectedVersion,
            HttpServletRequest http) {
        return imports.discardJob(id, expectedVersion, http);
    }

    @GetMapping("/imports/{id}/diagnostics")
    public ResponseEntity<byte[]> diagnostics(@PathVariable @Positive long id) {
        byte[] csv = imports.exportDiagnosticsCsv(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("result-import-" + id + "-diagnostics.csv", StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }

    @GetMapping("/mapping-profiles")
    public Page<ProfileSummary> listProfiles(
            @RequestParam(required = false) ProfileStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return mappings.listProfiles(status, page, size);
    }

    @GetMapping("/mapping-profiles/{id}")
    public ProfileDetail getProfile(@PathVariable @Positive long id) {
        return mappings.getProfile(id);
    }

    @PostMapping("/mapping-profiles")
    @ResponseStatus(HttpStatus.CREATED)
    public ProfileDetail createProfile(@Valid @RequestBody ProfileCreateCommand command, HttpServletRequest http) {
        return mappings.createProfile(command, http);
    }

    @PostMapping("/mapping-profiles/{id}/versions")
    @ResponseStatus(HttpStatus.CREATED)
    public ProfileDetail createProfileVersion(
            @PathVariable @Positive long id,
            @Valid @RequestBody ProfileVersionCommand command,
            HttpServletRequest http) {
        return mappings.createProfileVersion(id, command, http);
    }

    @PostMapping("/mapping-profiles/{id}/archive")
    public ProfileSummary archiveProfile(
            @PathVariable @Positive long id,
            @RequestParam @PositiveOrZero long expectedVersion,
            HttpServletRequest http) {
        return mappings.archiveProfile(id, expectedVersion, http);
    }
}
