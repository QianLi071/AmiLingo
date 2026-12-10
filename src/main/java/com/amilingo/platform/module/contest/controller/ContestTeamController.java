package com.amilingo.platform.module.contest.controller;

import com.amilingo.platform.common.config.security.SecurityUtil;
import com.amilingo.platform.common.dto.ApiResponse;
import com.amilingo.platform.module.contest.dto.ContestDtos.JoinTeamRequest;
import com.amilingo.platform.module.contest.dto.ContestDtos.TeamRequest;
import com.amilingo.platform.module.contest.dto.ContestDtos.TeamView;
import com.amilingo.platform.module.contest.service.ContestTeamService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 团队赛：组队、邀请码入队与老师审核接口。 */
@RestController
@RequestMapping("/api/v1/contest")
public class ContestTeamController {

    private final ContestTeamService teamService;

    public ContestTeamController(ContestTeamService teamService) {
        this.teamService = teamService;
    }

    @GetMapping("/competitions/{id}/teams/mine")
    public ApiResponse<TeamView> myTeam(@PathVariable("id") Long contestId) {
        return ApiResponse.ok(teamService.myTeam(SecurityUtil.getCurrentUserId(), contestId));
    }

    @PostMapping("/competitions/{id}/teams")
    public ApiResponse<TeamView> createTeam(@PathVariable("id") Long contestId,
                                            @Valid @RequestBody TeamRequest request) {
        return ApiResponse.ok("Team created",
                teamService.createTeam(SecurityUtil.getCurrentUserId(), contestId, request.name()));
    }

    @PostMapping("/teams/join")
    public ApiResponse<TeamView> joinTeam(@Valid @RequestBody JoinTeamRequest request) {
        return ApiResponse.ok("Joined the team",
                teamService.joinTeam(SecurityUtil.getCurrentUserId(), request.inviteCode()));
    }

    @DeleteMapping("/teams/{teamId}/leave")
    public ApiResponse<Void> leaveTeam(@PathVariable("teamId") Long teamId) {
        teamService.leaveTeam(SecurityUtil.getCurrentUserId(), teamId);
        return ApiResponse.ok("Left the team", null);
    }

    @DeleteMapping("/teams/{teamId}/members/{userId}")
    public ApiResponse<TeamView> removeMember(@PathVariable("teamId") Long teamId,
                                              @PathVariable("userId") Long memberUserId) {
        return ApiResponse.ok("Member removed",
                teamService.removeMember(SecurityUtil.getCurrentUserId(), teamId, memberUserId));
    }

    @GetMapping("/competitions/{id}/teams")
    public ApiResponse<List<TeamView>> listTeams(@PathVariable("id") Long contestId) {
        return ApiResponse.ok(teamService.listTeams(SecurityUtil.getCurrentUserId(), contestId));
    }

    @PostMapping("/teams/{teamId}/approve")
    public ApiResponse<TeamView> approveTeam(@PathVariable("teamId") Long teamId) {
        return ApiResponse.ok("Team approved",
                teamService.approveTeam(SecurityUtil.getCurrentUserId(), teamId));
    }

    @PostMapping("/teams/{teamId}/reject")
    public ApiResponse<TeamView> rejectTeam(@PathVariable("teamId") Long teamId) {
        return ApiResponse.ok("Team rejected",
                teamService.rejectTeam(SecurityUtil.getCurrentUserId(), teamId));
    }
}