package com.amilingo.platform.module.contest.controller;

import com.amilingo.platform.common.config.security.SecurityUtil;
import com.amilingo.platform.common.dto.ApiResponse;
import com.amilingo.platform.module.contest.dto.ContestDtos.AddJudgeRequest;
import com.amilingo.platform.module.contest.dto.ContestDtos.JudgeView;
import com.amilingo.platform.module.contest.service.ContestJudgeService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 比赛评委管理接口。 */
@RestController
@RequestMapping("/api/v1/contest")
public class ContestJudgeController {

    private final ContestJudgeService judgeService;

    public ContestJudgeController(ContestJudgeService judgeService) {
        this.judgeService = judgeService;
    }

    @GetMapping("/competitions/{id}/judges")
    public ApiResponse<List<JudgeView>> list(@PathVariable("id") Long contestId) {
        return ApiResponse.ok(judgeService.list(SecurityUtil.getCurrentUserId(), contestId));
    }

    @PostMapping("/competitions/{id}/judges")
    public ApiResponse<JudgeView> add(@PathVariable("id") Long contestId,
                                      @Valid @RequestBody AddJudgeRequest request) {
        return ApiResponse.ok("Judge assigned",
                judgeService.add(SecurityUtil.getCurrentUserId(), contestId, request.username()));
    }

    @DeleteMapping("/competitions/{id}/judges/{userId}")
    public ApiResponse<Void> remove(@PathVariable("id") Long contestId,
                                    @PathVariable("userId") Long judgeUserId) {
        judgeService.remove(SecurityUtil.getCurrentUserId(), contestId, judgeUserId);
        return ApiResponse.ok("Judge removed", null);
    }

    @GetMapping("/submissions/{id}/judges")
    public ApiResponse<List<JudgeView>> listForSubmission(@PathVariable("id") Long submissionId) {
        return ApiResponse.ok(judgeService.listForSubmission(
                SecurityUtil.getCurrentUserId(), submissionId));
    }

    @PostMapping("/submissions/{id}/judges")
    public ApiResponse<JudgeView> assignToSubmission(@PathVariable("id") Long submissionId,
                                                     @Valid @RequestBody AddJudgeRequest request) {
        return ApiResponse.ok("Judge assigned",
                judgeService.assignToSubmission(
                        SecurityUtil.getCurrentUserId(), submissionId, request.username()));
    }

    @DeleteMapping("/submissions/{id}/judges/{userId}")
    public ApiResponse<Void> removeFromSubmission(@PathVariable("id") Long submissionId,
                                                  @PathVariable("userId") Long judgeUserId) {
        judgeService.removeFromSubmission(
                SecurityUtil.getCurrentUserId(), submissionId, judgeUserId);
        return ApiResponse.ok("Judge removed", null);
    }
}