package com.amilingo.platform.module.career.controller;

import com.amilingo.platform.common.dto.ApiResponse;
import com.amilingo.platform.module.career.dto.request.MockInterviewTurnRequest;
import com.amilingo.platform.module.career.dto.response.MockInterviewTurnView;
import com.amilingo.platform.module.career.service.MockInterviewService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** AI mock interview (mock-interview skill): one request per interview turn. */
@RestController
@RequestMapping("/api/v1/career/mock-interviews")
public class MockInterviewController {

    private final MockInterviewService mockInterviewService;

    public MockInterviewController(MockInterviewService mockInterviewService) {
        this.mockInterviewService = mockInterviewService;
    }

    @PostMapping("/turns")
    public ApiResponse<MockInterviewTurnView> turn(@Valid @RequestBody MockInterviewTurnRequest request) {
        return ApiResponse.ok(mockInterviewService.turn(request));
    }
}
