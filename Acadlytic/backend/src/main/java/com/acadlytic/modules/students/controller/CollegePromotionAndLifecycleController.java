package com.acadlytic.modules.students.controller;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.modules.students.dto.BulkPromotionExecuteRequest;
import com.acadlytic.modules.students.dto.BulkPromotionExecuteResponse;
import com.acadlytic.modules.students.dto.BulkPromotionPreviewResponse;
import com.acadlytic.modules.students.dto.LifecycleRecordItemResponse;
import com.acadlytic.modules.students.dto.LifecycleSummaryResponse;
import com.acadlytic.modules.students.dto.PromoteSemesterRequest;
import com.acadlytic.modules.students.dto.PromoteSemesterResponse;
import com.acadlytic.modules.students.dto.StudentEnrollmentSummaryResponse;
import com.acadlytic.modules.students.dto.TransferSectionRequest;
import com.acadlytic.modules.students.dto.TransitionLifecycleRequest;
import com.acadlytic.modules.students.entity.StudentLifecycleStatus;
import com.acadlytic.modules.students.service.BulkPromotionService;
import com.acadlytic.modules.students.service.SemesterPromotionService;
import com.acadlytic.modules.students.service.StudentLifecycleService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/college")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
public class CollegePromotionAndLifecycleController {

    private final SemesterPromotionService promotionService;
    private final BulkPromotionService bulkPromotionService;
    private final StudentLifecycleService lifecycleService;

    public CollegePromotionAndLifecycleController(
            SemesterPromotionService promotionService,
            BulkPromotionService bulkPromotionService,
            StudentLifecycleService lifecycleService) {
        this.promotionService = promotionService;
        this.bulkPromotionService = bulkPromotionService;
        this.lifecycleService = lifecycleService;
    }

    @PostMapping("/enrollments/{enrollmentId}/promote")
    public PromoteSemesterResponse promoteIndividual(
            @PathVariable Long enrollmentId,
            @Valid @RequestBody PromoteSemesterRequest request,
            HttpServletRequest httpRequest) {
        return promotionService.promoteIndividual(enrollmentId, request, httpRequest);
    }

    @GetMapping("/promotions/preview")
    public BulkPromotionPreviewResponse previewBulkPromotion(
            @RequestParam Long courseId,
            @RequestParam Long batchId,
            @RequestParam int fromSemesterNumber,
            @RequestParam(required = false) Long sectionId,
            @RequestParam Long targetAcademicYearId) {
        return bulkPromotionService.previewBulkPromotion(
                courseId, batchId, fromSemesterNumber, sectionId, targetAcademicYearId);
    }

    @PostMapping("/promotions/execute")
    public BulkPromotionExecuteResponse executeBulkPromotion(
            @Valid @RequestBody BulkPromotionExecuteRequest request,
            HttpServletRequest httpRequest) {
        return bulkPromotionService.executeBulkPromotion(request, httpRequest);
    }

    @GetMapping("/lifecycle/summary")
    public LifecycleSummaryResponse getLifecycleSummary() {
        return lifecycleService.getSummary();
    }

    @GetMapping("/lifecycle/records")
    public PageResponse<LifecycleRecordItemResponse> listLifecycleRecords(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) Long batchId,
            @RequestParam(required = false) Long sectionId,
            @RequestParam(required = false) StudentLifecycleStatus lifecycleStatus,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return lifecycleService.listLifecycleRecords(
                search, courseId, batchId, sectionId, lifecycleStatus, page, size);
    }

    @PostMapping("/enrollments/{enrollmentId}/lifecycle")
    public StudentEnrollmentSummaryResponse transitionLifecycle(
            @PathVariable Long enrollmentId,
            @Valid @RequestBody TransitionLifecycleRequest request,
            HttpServletRequest httpRequest) {
        return lifecycleService.transitionLifecycle(enrollmentId, request, httpRequest);
    }

    @PostMapping("/enrollments/{enrollmentId}/section-transfer")
    public StudentEnrollmentSummaryResponse transferSection(
            @PathVariable Long enrollmentId,
            @Valid @RequestBody TransferSectionRequest request,
            HttpServletRequest httpRequest) {
        return lifecycleService.transferSection(enrollmentId, request, httpRequest);
    }
}
