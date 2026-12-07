package com.amilingo.platform.module.contest.controller;

import com.amilingo.platform.common.config.security.SecurityUtil;
import com.amilingo.platform.common.dto.ApiResponse;
import com.amilingo.platform.module.contest.dto.ContestDtos.AwardRequest;
import com.amilingo.platform.module.contest.dto.ContestDtos.JudgeScoreRequest;
import com.amilingo.platform.module.contest.dto.ContestDtos.LeaderboardEntry;
import com.amilingo.platform.module.contest.dto.ContestDtos.SubmissionRequest;
import com.amilingo.platform.module.contest.dto.ContestDtos.SubmissionView;
import com.amilingo.platform.module.contest.service.ContestSubmissionService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 竞赛作品提交、评委打分与排行榜接口。 */
@RestController
@RequestMapping("/api/v1/contest")
public class ContestSubmissionController {

    private final ContestSubmissionService submissionService;

    public ContestSubmissionController(ContestSubmissionService submissionService) {
        this.submissionService = submissionService;
    }

    @GetMapping("/competitions/{id}/submissions/mine")
    public ApiResponse<SubmissionView> mySubmission(@PathVariable("id") Long contestId) {
        return ApiResponse.ok(submissionService.mySubmission(SecurityUtil.getCurrentUserId(), contestId));
    }

    @PostMapping("/competitions/{id}/submissions")
    public ApiResponse<SubmissionView> submit(@PathVariable("id") Long contestId,
                                              @Valid @RequestBody SubmissionRequest request) {
        return ApiResponse.ok("Submission saved",
                submissionService.submit(SecurityUtil.getCurrentUserId(), contestId, request));
    }

    @GetMapping("/competitions/{id}/submissions")
    public ApiResponse<List<SubmissionView>> listSubmissions(@PathVariable("id") Long contestId) {
        return ApiResponse.ok(submissionService.listForTeacher(
                SecurityUtil.getCurrentUserId(), contestId));
    }

    @PostMapping("/submissions/{id}/scores")
    public ApiResponse<SubmissionView> score(@PathVariable("id") Long submissionId,
                                             @Valid @RequestBody JudgeScoreRequest request) {
        return ApiResponse.ok("Score saved",
                submissionService.score(SecurityUtil.getCurrentUserId(), submissionId, request));
    }

    @GetMapping("/competitions/{id}/leaderboard")
    public ApiResponse<List<LeaderboardEntry>> leaderboard(@PathVariable("id") Long contestId) {
        return ApiResponse.ok(submissionService.leaderboard(SecurityUtil.getCurrentUserId(), contestId));
    }

    @PostMapping("/competitions/{id}/results/publish")
    public ApiResponse<Void> publishResults(@PathVariable("id") Long contestId) {
        submissionService.publishResults(SecurityUtil.getCurrentUserId(), contestId, true);
        return ApiResponse.ok("Results published", null);
    }

    @PostMapping("/competitions/{id}/results/unpublish")
    public ApiResponse<Void> unpublishResults(@PathVariable("id") Long contestId) {
        submissionService.publishResults(SecurityUtil.getCurrentUserId(), contestId, false);
        return ApiResponse.ok("Results unpublished", null);
    }

    @PostMapping("/submissions/{id}/award")
    public ApiResponse<SubmissionView> setAward(@PathVariable("id") Long submissionId,
                                                @Valid @RequestBody AwardRequest request) {
        return ApiResponse.ok("Award saved",
                submissionService.setAward(SecurityUtil.getCurrentUserId(), submissionId, request.award()));
    }

    @GetMapping(value = "/competitions/{id}/certificate", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> certificate(@PathVariable("id") Long contestId) {
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(submissionService.certificateHtml(SecurityUtil.getCurrentUserId(), contestId));
    }

    /** 公开证书校验页，无需登录。 */
    @GetMapping(value = "/certificates/{code}", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> verifyCertificate(@PathVariable("code") String code) {
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(submissionService.certificateByCode(code));
    }
}