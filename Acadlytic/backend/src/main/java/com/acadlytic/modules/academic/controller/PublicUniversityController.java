package com.acadlytic.modules.academic.controller;

import com.acadlytic.common.response.ApiResponse;
import com.acadlytic.modules.academic.dto.UniversityResponse;
import com.acadlytic.modules.academic.service.UniversityMasterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/public/universities")
@Tag(name = "Public Universities", description = "Public active university discovery for college registration")
public class PublicUniversityController {

    private final UniversityMasterService universityMasterService;

    public PublicUniversityController(UniversityMasterService universityMasterService) {
        this.universityMasterService = universityMasterService;
    }

    @GetMapping
    @Operation(summary = "List active universities available for college registration")
    public ApiResponse<List<UniversityResponse>> listActiveUniversities() {
        return ApiResponse.success(
                "Active universities retrieved successfully.",
                universityMasterService.listActiveUniversitiesForRegistration());
    }
}
