package com.amilingo.platform.module.contest.controller;

import com.amilingo.platform.common.config.security.SecurityUtil;
import com.amilingo.platform.common.dto.ApiResponse;
import com.amilingo.platform.module.contest.dto.ContestDtos.AiModelView;
import com.amilingo.platform.module.contest.dto.ContestDtos.AiReportRequest;
import com.amilingo.platform.module.contest.dto.ContestDtos.AiReportView;
import com.amilingo.platform.module.contest.dto.ContestDtos.ArticleVersionView;
import com.amilingo.platform.module.contest.dto.ContestDtos.AuditLogView;
import com.amilingo.platform.module.contest.dto.ContestDtos.CompetitionPage;
import com.amilingo.platform.module.contest.dto.ContestDtos.CompetitionRequest;
import com.amilingo.platform.module.contest.dto.ContestDtos.CompetitionView;
import com.amilingo.platform.module.contest.dto.ContestDtos.ContestantView;
import com.amilingo.platform.module.contest.dto.ContestDtos.ProfileView;
import com.amilingo.platform.module.contest.dto.ContestDtos.RegistrationView;
import com.amilingo.platform.module.contest.dto.ContestDtos.UpdateProfileRequest;
import com.amilingo.platform.module.contest.service.CompetitionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 竞赛区：身份切换、比赛发布与报名接口。 */
@RestController
@RequestMapping("/api/v1/contest")
public class CompetitionController {

    private final CompetitionService competitionService;

    public CompetitionController(CompetitionService competitionService) {
        this.competitionService = competitionService;
    }

    @GetMapping("/profile")
    public ApiResponse<ProfileView> profile() {
        return ApiResponse.ok(competitionService.profile(SecurityUtil.getCurrentUserId()));
    }

    @PutMapping("/profile")
    public ApiResponse<ProfileView> updateProfile(@Valid @RequestBody UpdateProfileRequest request) {
        return ApiResponse.ok("Role updated",
                competitionService.updateProfile(SecurityUtil.getCurrentUserId(), request.role()));
    }

    @GetMapping("/competitions")
    public ApiResponse<List<CompetitionView>> listCompetitions() {
        return ApiResponse.ok(competitionService.listCompetitions(SecurityUtil.getCurrentUserId()));
    }

    @GetMapping("/competitions/search")
    public ApiResponse<CompetitionPage> searchCompetitions(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "sort", required = false) String sort,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "9") int size) {
        return ApiResponse.ok(competitionService.searchCompetitions(
                SecurityUtil.getCurrentUserId(), keyword, category, status, sort, page, size));
    }

    @PostMapping("/competitions")
    public ApiResponse<CompetitionView> createCompetition(@Valid @RequestBody CompetitionRequest request) {
        return ApiResponse.ok("Competition published",
                competitionService.createCompetition(SecurityUtil.getCurrentUserId(), request));
    }

    @GetMapping("/competitions/{id}")
    public ApiResponse<CompetitionView> competition(@PathVariable("id") Long contestId) {
        return ApiResponse.ok(competitionService.competition(SecurityUtil.getCurrentUserId(), contestId));
    }

    @PutMapping("/competitions/{id}")
    public ApiResponse<CompetitionView> updateCompetition(@PathVariable("id") Long contestId,
                                                          @Valid @RequestBody CompetitionRequest request) {
        return ApiResponse.ok("Competition updated",
                competitionService.updateCompetition(SecurityUtil.getCurrentUserId(), contestId, request));
    }

    @PostMapping("/competitions/{id}/publish")
    public ApiResponse<CompetitionView> publishCompetition(@PathVariable("id") Long contestId) {
        return ApiResponse.ok("Competition published",
                competitionService.publishCompetition(SecurityUtil.getCurrentUserId(), contestId));
    }

    @PostMapping("/competitions/{id}/close")
    public ApiResponse<CompetitionView> closeCompetition(@PathVariable("id") Long contestId) {
        return ApiResponse.ok("Registration closed",
                competitionService.setRegistrationOpen(SecurityUtil.getCurrentUserId(), contestId, false));
    }

    @GetMapping("/competitions/{id}/versions")
    public ApiResponse<List<ArticleVersionView>> articleVersions(@PathVariable("id") Long contestId) {
        return ApiResponse.ok(competitionService.articleVersions(SecurityUtil.getCurrentUserId(), contestId));
    }

    @GetMapping("/competitions/{id}/related")
    public ApiResponse<List<CompetitionView>> relatedCompetitions(@PathVariable("id") Long contestId) {
        return ApiResponse.ok(competitionService.relatedCompetitions(
                SecurityUtil.getCurrentUserId(), contestId));
    }

    @GetMapping("/competitions/{id}/audit")
    public ApiResponse<List<AuditLogView>> auditLog(@PathVariable("id") Long contestId) {
        return ApiResponse.ok(competitionService.auditLog(SecurityUtil.getCurrentUserId(), contestId));
    }

    @PostMapping("/competitions/{id}/reopen")
    public ApiResponse<CompetitionView> reopenCompetition(@PathVariable("id") Long contestId) {
        return ApiResponse.ok("Registration reopened",
                competitionService.setRegistrationOpen(SecurityUtil.getCurrentUserId(), contestId, true));
    }

    @DeleteMapping("/competitions/{id}")
    public ApiResponse<CompetitionView> cancelCompetition(@PathVariable("id") Long contestId) {
        return ApiResponse.ok("Competition removed",
                competitionService.cancelCompetition(SecurityUtil.getCurrentUserId(), contestId));
    }

    @GetMapping("/ai/models")
    public ApiResponse<AiModelView> aiModels() {
        return ApiResponse.ok(competitionService.aiModels(SecurityUtil.getCurrentUserId()));
    }

    @PostMapping("/ai/report")
    public ApiResponse<AiReportView> generateReport(@Valid @RequestBody AiReportRequest request) {
        return ApiResponse.ok("Report generated",
                competitionService.generateReport(SecurityUtil.getCurrentUserId(), request));
    }

    @GetMapping("/competitions/mine")
    public ApiResponse<List<CompetitionView>> myCompetitions() {
        return ApiResponse.ok(competitionService.myCompetitions(SecurityUtil.getCurrentUserId()));
    }

    @GetMapping("/competitions/{id}/registrations")
    public ApiResponse<List<ContestantView>> contestants(@PathVariable("id") Long contestId) {
        return ApiResponse.ok(competitionService.contestants(SecurityUtil.getCurrentUserId(), contestId));
    }

    @PostMapping("/competitions/{id}/registrations/{userId}/approve")
    public ApiResponse<ContestantView> approveRegistration(@PathVariable("id") Long contestId,
                                                           @PathVariable("userId") Long studentId) {
        return ApiResponse.ok("Registration approved",
                competitionService.approveRegistration(
                        SecurityUtil.getCurrentUserId(), contestId, studentId));
    }

    @PostMapping("/competitions/{id}/registrations/{userId}/reject")
    public ApiResponse<ContestantView> rejectRegistration(@PathVariable("id") Long contestId,
                                                          @PathVariable("userId") Long studentId) {
        return ApiResponse.ok("Registration rejected",
                competitionService.rejectRegistration(
                        SecurityUtil.getCurrentUserId(), contestId, studentId));
    }

    @GetMapping(value = "/competitions/{id}/registrations.csv", produces = "text/csv")
    public ResponseEntity<String> exportContestants(@PathVariable("id") Long contestId) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"contest-registrants.csv\"")
                .body(competitionService.contestantsCsv(SecurityUtil.getCurrentUserId(), contestId));
    }

    @PostMapping("/competitions/{id}/register")
    public ApiResponse<RegistrationView> register(@PathVariable("id") Long contestId) {
        return ApiResponse.ok("Registered successfully",
                competitionService.register(SecurityUtil.getCurrentUserId(), contestId));
    }

    @DeleteMapping("/competitions/{id}/registration")
    public ApiResponse<RegistrationView> cancelRegistration(@PathVariable("id") Long contestId) {
        return ApiResponse.ok("Registration cancelled",
                competitionService.cancelRegistration(SecurityUtil.getCurrentUserId(), contestId));
    }

    @GetMapping("/registrations")
    public ApiResponse<List<RegistrationView>> myRegistrations() {
        return ApiResponse.ok(competitionService.myRegistrations(SecurityUtil.getCurrentUserId()));
    }
}