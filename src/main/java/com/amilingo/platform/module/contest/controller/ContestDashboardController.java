package com.amilingo.platform.module.contest.controller;

import com.amilingo.platform.common.config.security.SecurityUtil;
import com.amilingo.platform.common.dto.ApiResponse;
import com.amilingo.platform.module.contest.dto.ContestDtos.DashboardView;
import com.amilingo.platform.module.contest.service.ContestDashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 竞赛区数据看板接口。 */
@RestController
@RequestMapping("/api/v1/contest")
public class ContestDashboardController {

    private final ContestDashboardService dashboardService;

    public ContestDashboardController(ContestDashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/dashboard")
    public ApiResponse<DashboardView> dashboard() {
        return ApiResponse.ok(dashboardService.dashboard(SecurityUtil.getCurrentUserId()));
    }
}