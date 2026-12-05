package com.amilingo.platform.module.career.controller;

import com.amilingo.platform.common.dto.ApiResponse;
import com.amilingo.platform.module.career.dto.request.ResumeImprovementRequest;
import com.amilingo.platform.module.career.dto.response.ResumeImprovementView;
import com.amilingo.platform.module.career.service.ResumeImprovementService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** AI 简历提升接口（great-resume skill）。 */
@RestController
@RequestMapping("/api/v1/career/resume-improvements")
public class ResumeImprovementController {

    private final ResumeImprovementService resumeImprovementService;

    public ResumeImprovementController(ResumeImprovementService resumeImprovementService) {
        this.resumeImprovementService = resumeImprovementService;
    }

    @PostMapping
    public ApiResponse<ResumeImprovementView> improve(@Valid @RequestBody ResumeImprovementRequest request) {
        return ApiResponse.ok(resumeImprovementService.improve(request));
    }
}
