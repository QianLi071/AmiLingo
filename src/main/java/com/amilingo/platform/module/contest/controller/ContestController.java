package com.amilingo.platform.module.contest.controller;

import com.amilingo.platform.common.config.security.SecurityUtil;
import com.amilingo.platform.common.dto.ApiResponse;
import com.amilingo.platform.module.contest.dto.ContestDtos.ExamEventRequest;
import com.amilingo.platform.module.contest.dto.ContestDtos.ExamEventView;
import com.amilingo.platform.module.contest.dto.ContestDtos.SeatSubscriptionView;
import com.amilingo.platform.module.contest.service.ContestService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 考试场次与考位订阅接口。 */
@RestController
@RequestMapping("/api/v1/contest")
public class ContestController {

    private final ContestService contestService;

    public ContestController(ContestService contestService) {
        this.contestService = contestService;
    }

    @GetMapping("/events")
    public ApiResponse<List<ExamEventView>> listEvents() {
        return ApiResponse.ok(contestService.listEvents());
    }

    @PostMapping("/events")
    public ApiResponse<ExamEventView> saveEvent(@Valid @RequestBody ExamEventRequest request) {
        return ApiResponse.ok("Exam event saved",
                contestService.saveEvent(SecurityUtil.getCurrentUserId(), request));
    }

    @GetMapping("/subscriptions")
    public ApiResponse<List<SeatSubscriptionView>> mySubscriptions() {
        return ApiResponse.ok(contestService.mySubscriptions(SecurityUtil.getCurrentUserId()));
    }

    @PostMapping("/subscriptions")
    public ApiResponse<SeatSubscriptionView> subscribe(@Valid @RequestBody SubscribeRequest request) {
        return ApiResponse.ok("Subscribed successfully",
                contestService.subscribe(SecurityUtil.getCurrentUserId(), request.eventId()));
    }

    @PostMapping("/subscriptions/{id}/unsubscribe")
    public ApiResponse<Void> unsubscribe(@PathVariable("id") Long id) {
        contestService.unsubscribe(SecurityUtil.getCurrentUserId(), id);
        return ApiResponse.ok("Subscription cancelled", null);
    }

    /** 订阅请求体。 */
    public record SubscribeRequest(@NotNull(message = "eventId is required") Long eventId) {
    }
}