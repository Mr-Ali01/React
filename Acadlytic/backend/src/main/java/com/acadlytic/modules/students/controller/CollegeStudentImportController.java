package com.acadlytic.modules.students.controller;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.students.dto.ConfirmStudentImportRequest;
import com.acadlytic.modules.students.dto.StudentImportJobResponse;
import com.acadlytic.modules.students.dto.StudentImportTemplateMetadataResponse;
import com.acadlytic.modules.students.entity.ImportFileFormat;
import com.acadlytic.modules.students.service.StudentImportService;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/college/students/imports")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
public class CollegeStudentImportController {

    private final StudentImportService importService;
    private final ObjectMapper objectMapper;

    public CollegeStudentImportController(
            StudentImportService importService,
            ObjectMapper objectMapper) {
        this.importService = importService;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/template-metadata")
    public StudentImportTemplateMetadataResponse getTemplateMetadata() {
        return importService.getTemplateMetadata();
    }

    @GetMapping("/template")
    public ResponseEntity<byte[]> downloadTemplate(
            @RequestParam(defaultValue = "XLSX") ImportFileFormat format) {
        byte[] bytes = importService.downloadTemplate(format);
        String filename = format == ImportFileFormat.XLSX
                ? "acadlytic-student-import-template.xlsx"
                : "acadlytic-student-import-template.csv";
        MediaType mediaType = format == ImportFileFormat.XLSX
                ? MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                : MediaType.parseMediaType("text/csv; charset=UTF-8");

        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
        headers.setContentType(mediaType);
        return ResponseEntity.ok().headers(headers).body(bytes);
    }

    @PostMapping(value = "/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<StudentImportJobResponse> previewImport(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "columnMapping", required = false) String columnMappingJson,
            HttpServletRequest httpRequest) {
        Map<String, String> mapping = parseMapping(columnMappingJson);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(importService.previewImport(file, mapping, httpRequest));
    }

    @PostMapping("/{jobId}/confirm")
    public StudentImportJobResponse confirmImport(
            @PathVariable Long jobId,
            @Valid @RequestBody ConfirmStudentImportRequest request,
            HttpServletRequest httpRequest) {
        return importService.confirmImport(jobId, request, httpRequest);
    }

    @PostMapping("/{jobId}/resume")
    public StudentImportJobResponse resumeImport(
            @PathVariable Long jobId,
            @Valid @RequestBody ConfirmStudentImportRequest request,
            HttpServletRequest httpRequest) {
        return importService.resumeImport(jobId, request, httpRequest);
    }

    @GetMapping
    public List<StudentImportJobResponse> listJobs() {
        return importService.listJobs();
    }

    @GetMapping("/{jobId}")
    public StudentImportJobResponse getJob(@PathVariable Long jobId) {
        return importService.getJob(jobId);
    }

    @GetMapping("/{jobId}/report")
    public ResponseEntity<byte[]> exportReport(
            @PathVariable Long jobId,
            @RequestParam(defaultValue = "CSV") ImportFileFormat format) {
        byte[] bytes = importService.exportReport(jobId, format);
        String filename = format == ImportFileFormat.XLSX
                ? "student-import-report-" + jobId + ".xlsx"
                : "student-import-report-" + jobId + ".csv";
        MediaType mediaType = format == ImportFileFormat.XLSX
                ? MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                : MediaType.parseMediaType("text/csv; charset=UTF-8");

        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
        headers.setContentType(mediaType);
        return ResponseEntity.ok().headers(headers).body(bytes);
    }

    private Map<String, String> parseMapping(String json) {
        if (json == null) {
            return Map.of();
        }
        JsonNode root;
        try {
            root = objectMapper.reader()
                    .with(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                    .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .readTree(json);
        } catch (JsonProcessingException ex) {
            throw invalidMapping();
        }
        if (root == null || !root.isObject()) throw invalidMapping();
        Map<String, String> mapping = new LinkedHashMap<>();
        var entries = root.fields();
        while (entries.hasNext()) {
            var entry = entries.next();
            if (!entry.getValue().isTextual()) throw invalidMapping();
            mapping.put(entry.getKey(), entry.getValue().textValue());
        }
        return mapping;
    }

    private AppException invalidMapping() {
        return new AppException("IMPORT_COLUMN_MAPPING_INVALID",
                "Invalid Column Mapping format. Provide a JSON object with unique application field keys and text source headers.",
                HttpStatus.BAD_REQUEST);
    }
}
