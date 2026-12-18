package com.acadlytic.modules.results.controller;

import com.acadlytic.modules.results.dto.ResultGovernanceDtos.*;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
import com.acadlytic.modules.results.service.PolicyAssignmentService;
import com.acadlytic.modules.results.service.ResultPolicyImpactService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/college/results")
@ConditionalOnProperty(name = "app.results.governance.enabled", havingValue = "true")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
@Validated
public class CollegeResultGovernanceController {
    private final PolicyAssignmentService assignments;
    private final ResultPolicyImpactService impacts;

    public CollegeResultGovernanceController(PolicyAssignmentService assignments, ResultPolicyImpactService impacts) {
        this.assignments = assignments;
        this.impacts = impacts;
    }

    @GetMapping("/course-policy-assignments")
    public Assignments assignments(@RequestParam(defaultValue = "0") @Min(0) int page,
                                   @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return assignments.list(page, size);
    }

    @GetMapping("/policy-comparisons")
    public Comparison comparison(@RequestParam(required = false) @Positive Long beforeVersionId,
                                 @RequestParam @Positive long afterVersionId) {
        return impacts.compare(beforeVersionId, afterVersionId);
    }

    @GetMapping("/audit-events")
    public Page<Audit> audit(@RequestParam(defaultValue = "0") @Min(0) int page,
                             @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return impacts.audit(page, size);
    }

    @PostMapping("/policy-impacts")
    @ResponseStatus(HttpStatus.CREATED)
    public Preview preview(@Valid @RequestBody ImpactCommand command, HttpServletRequest http) {
        return impacts.preview(command, http);
    }

    @PostMapping("/policy-activations")
    @PreAuthorize("hasRole('COLLEGE_OWNER')")
    public Receipt activate(@Valid @RequestBody ActivationCommand command, HttpServletRequest http) {
        return impacts.activate(command, http);
    }

    @PatchMapping("/display-preferences/{id}")
    public CourseDisplay display(@PathVariable @Positive long id, @Valid @RequestBody DisplayCommand command,
                                 HttpServletRequest http) {
        return assignments.updateDisplay(id, command, http);
    }
}
