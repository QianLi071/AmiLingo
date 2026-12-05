package com.amilingo.platform.module.career.controller;

import com.amilingo.platform.common.dto.ApiResponse;
import com.amilingo.platform.module.career.dto.request.InterviewScreeningRequest;
import com.amilingo.platform.module.career.dto.request.ScreeningImageRequest;
import com.amilingo.platform.module.career.dto.response.InterviewScreeningView;
import com.amilingo.platform.module.career.dto.response.ScreeningExtractionView;
import com.amilingo.platform.module.career.service.InterviewScreeningService;
import com.amilingo.platform.module.career.service.ScreeningImageService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Interview screening: is this interview worth attending, or is it a scam job? */
@RestController
@RequestMapping("/api/v1/career/interview-screenings")
public class InterviewScreeningController {

    private final InterviewScreeningService screeningService;
    private final ScreeningImageService imageService;

    public InterviewScreeningController(InterviewScreeningService screeningService, ScreeningImageService imageService) {
        this.screeningService = screeningService;
        this.imageService = imageService;
    }

    @PostMapping
    public ApiResponse<InterviewScreeningView> screen(@Valid @RequestBody InterviewScreeningRequest request) {
        return ApiResponse.ok(screeningService.screen(request));
    }

    /** Reads screenshots into form fields; the student reviews them before running the check. */
    @PostMapping("/extractions")
    public ApiResponse<ScreeningExtractionView> extract(@Valid @RequestBody ScreeningImageRequest request) {
        return ApiResponse.ok(imageService.read(request.images()));
    }
}
