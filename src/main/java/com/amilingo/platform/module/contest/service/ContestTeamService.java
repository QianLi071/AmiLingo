package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.contest.dto.ContestDtos.TeamMemberView;
import com.amilingo.platform.module.contest.dto.ContestDtos.TeamView;
import com.amilingo.platform.module.contest.entity.Competition;
import com.amilingo.platform.module.contest.entity.ContestRegistration;
import com.amilingo.platform.module.contest.entity.ContestTeam;
import com.amilingo.platform.module.contest.entity.ContestTeamMember;
import com.amilingo.platform.module.contest.enums.CompetitionStatus;
import com.amilingo.platform.module.contest.enums.ContestRole;
import com.amilingo.platform.module.contest.enums.RegistrationStatus;
import com.amilingo.platform.module.contest.enums.TeamStatus;
import com.amilingo.platform.module.contest.repository.CompetitionRepository;
import com.amilingo.platform.module.contest.repository.ContestRegistrationRepository;
import com.amilingo.platform.module.contest.repository.ContestTeamMemberRepository;
import com.amilingo.platform.module.contest.repository.ContestTeamRepository;
import com.amilingo.platform.module.user.entity.user.User;
import com.amilingo.platform.module.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** 团队赛：组队、邀请码入队、队长管理以及老师审核。 */
@Service
public class ContestTeamService {

    private final ContestTeamRepository teamRepository;
    private final ContestTeamMemberRepository memberRepository;
    private final CompetitionRepository competitionRepository;
    private final ContestRegistrationRepository registrationRepository;
    private final UserRepository userRepository;
    private final CompetitionService competitionService;
    private final ContestNotificationService notificationService;
    private final ContestAuditService auditService;

    public ContestTeamService(ContestTeamRepository teamRepository,
                              ContestTeamMemberRepository memberRepository,
                              CompetitionRepository competitionRepository,
                              ContestRegistrationRepository registrationRepository,
                              UserRepository userRepository,
                              CompetitionService competitionService,
                              ContestNotificationService notificationService,
                              ContestAuditService auditService) {
        this.teamRepository = teamRepository;
        this.memberRepository = memberRepository;
        this.competitionRepository = competitionRepository;
        this.registrationRepository = registrationRepository;
        this.userRepository = userRepository;
        this.competitionService = competitionService;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    /** 当前用户在某场比赛中的队伍；未组队时返回 null。 */
    @Transactional(readOnly = true)
    public TeamView myTeam(Long userId, Long contestId) {
        Competition competition = requireCompetition(contestId);
        return memberRepository.findByContestIdAndUserId(contestId, userId)
                .flatMap(member -> teamRepository.findById(member.getTeamId()))
                .map(team -> toTeamView(team, competition))
                .orElse(null);
    }

    /** 学生创建队伍并自动完成报名；队长为当前用户。 */
    @Transactional
    public TeamView createTeam(Long userId, Long contestId, String name) {
        requireStudent(userId);
        Competition competition = requireCompetition(contestId);
        if (!competition.isTeamMode()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This competition uses individual registration.");
        }
        if (competition.getStatus() != CompetitionStatus.PUBLISHED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Registration is closed.");
        }
        if (memberRepository.existsByContestIdAndUserId(contestId, userId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "You are already in a team for this competition.");
        }
        // 先走统一的报名校验，失败时不会留下空队伍。
        competitionService.registerTeamMember(userId, contestId);

        ContestTeam team = ContestTeam.builder()
                .contestId(contestId)
                .name(name.trim())
                .inviteCode(newInviteCode())
                .captainUserId(userId)
                .status(competition.isRequiresApproval() ? TeamStatus.PENDING : TeamStatus.APPROVED)
                .build();
        ContestTeam saved = teamRepository.save(team);
        memberRepository.save(ContestTeamMember.builder()
                .teamId(saved.getId())
                .contestId(contestId)
                .userId(userId)
                .build());
        return toTeamView(saved, competition);
    }

    /** 通过邀请码加入队伍，并自动完成报名。 */
    @Transactional
    public TeamView joinTeam(Long userId, String inviteCode) {
        requireStudent(userId);
        ContestTeam team = teamRepository.findByInviteCodeIgnoreCase(inviteCode.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Invalid invite code."));
        Competition competition = requireCompetition(team.getContestId());
        if (team.getStatus() == TeamStatus.REJECTED || team.getStatus() == TeamStatus.CANCELLED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This team is no longer accepting members.");
        }
        if (competition.getStatus() != CompetitionStatus.PUBLISHED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Registration is closed.");
        }
        if (memberRepository.existsByContestIdAndUserId(team.getContestId(), userId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "You are already in a team for this competition.");
        }
        long memberCount = memberRepository.countByTeamId(team.getId());
        if (memberCount >= competition.effectiveMaxTeamSize()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This team is full.");
        }

        competitionService.registerTeamMember(userId, team.getContestId());
        memberRepository.save(ContestTeamMember.builder()
                .teamId(team.getId())
                .contestId(team.getContestId())
                .userId(userId)
                .build());
        notificationService.notify(team.getCaptainUserId(), team.getContestId(), "TEAM_MEMBER_JOINED",
                displayName(userId) + " joined your team \"" + team.getName() + "\".");
        return toTeamView(team, competition);
    }

    /** 离开队伍；队长只有在队伍仅剩自己时才能离开（此时队伍解散）。 */
    @Transactional
    public void leaveTeam(Long userId, Long teamId) {
        requireStudent(userId);
        ContestTeam team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Team not found."));
        ContestTeamMember member = memberRepository.findByTeamIdAndUserId(teamId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "You are not in this team."));

        if (userId.equals(team.getCaptainUserId()) && memberRepository.countByTeamId(teamId) > 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "The captain cannot leave while other members remain.");
        }

        cancelIfRegistered(userId, team.getContestId());
        memberRepository.delete(member);
        if (userId.equals(team.getCaptainUserId())) {
            team.setStatus(TeamStatus.CANCELLED);
            teamRepository.save(team);
        }
    }

    /** 队长移除队员，同时取消该队员的报名。 */
    @Transactional
    public TeamView removeMember(Long userId, Long teamId, Long memberUserId) {
        ContestTeam team = requireTeam(teamId);
        if (!team.getCaptainUserId().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the team captain can remove members.");
        }
        if (memberUserId.equals(userId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The captain cannot remove themselves.");
        }
        ContestTeamMember member = memberRepository.findByTeamIdAndUserId(teamId, memberUserId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "This user is not in the team."));
        Competition competition = requireCompetition(team.getContestId());
        cancelIfRegistered(memberUserId, team.getContestId());
        memberRepository.delete(member);
        notificationService.notify(memberUserId, team.getContestId(), "TEAM_MEMBER_REMOVED",
                "You were removed from team \"" + team.getName() + "\".");
        return toTeamView(team, competition);
    }

    /** 老师查看自己比赛的全部队伍。 */
    @Transactional(readOnly = true)
    public List<TeamView> listTeams(Long userId, Long contestId) {
        Competition competition = requireOwnedCompetition(userId, contestId);
        List<ContestTeam> teams = teamRepository.findByContestIdOrderByCreatedAtDesc(contestId);
        Map<Long, List<ContestTeamMember>> members = memberRepository
                .findByTeamIdInOrderByJoinedAtAsc(teams.stream().map(ContestTeam::getId).toList())
                .stream()
                .collect(Collectors.groupingBy(ContestTeamMember::getTeamId));
        return teams.stream()
                .map(team -> toTeamView(team, competition, members.getOrDefault(team.getId(), List.of())))
                .toList();
    }

    /** 老师通过整支队伍：逐成员复用个人报名的审核逻辑。 */
    @Transactional
    public TeamView approveTeam(Long userId, Long teamId) {
        ContestTeam team = requireTeam(teamId);
        Competition competition = requireOwnedCompetition(userId, team.getContestId());
        if (team.getStatus() == TeamStatus.CANCELLED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This team has been cancelled.");
        }
        List<ContestTeamMember> members = memberRepository.findByTeamIdOrderByJoinedAtAsc(teamId);
        for (ContestTeamMember member : members) {
            registrationRepository.findByContestIdAndUserId(team.getContestId(), member.getUserId())
                    .filter(registration -> registration.getStatus() == RegistrationStatus.PENDING)
                    .ifPresent(ignored -> competitionService.approveRegistration(
                            userId, team.getContestId(), member.getUserId()));
        }
        team.setStatus(TeamStatus.APPROVED);
        ContestTeam saved = teamRepository.save(team);
        members.forEach(member -> notificationService.notify(
                member.getUserId(), team.getContestId(), "TEAM_APPROVED",
                "Your team \"" + team.getName() + "\" was approved."));
        auditService.record(userId, team.getContestId(), "TEAM_APPROVED", team.getName());
        return toTeamView(saved, competition, members);
    }

    /** 老师拒绝整支队伍，并取消全部成员的报名。 */
    @Transactional
    public TeamView rejectTeam(Long userId, Long teamId) {
        ContestTeam team = requireTeam(teamId);
        Competition competition = requireOwnedCompetition(userId, team.getContestId());
        List<ContestTeamMember> members = memberRepository.findByTeamIdOrderByJoinedAtAsc(teamId);
        List<ContestRegistration> cancelled = registrationRepository
                .findByContestIdAndStatusInOrderByCreatedAtAsc(team.getContestId(), List.of(
                        RegistrationStatus.PENDING, RegistrationStatus.REGISTERED, RegistrationStatus.WAITLIST))
                .stream()
                .filter(registration -> members.stream()
                        .anyMatch(member -> member.getUserId().equals(registration.getUserId())))
                .toList();
        cancelled.forEach(registration -> registration.setStatus(RegistrationStatus.CANCELLED));
        registrationRepository.saveAll(cancelled);
        team.setStatus(TeamStatus.REJECTED);
        ContestTeam saved = teamRepository.save(team);
        members.forEach(member -> notificationService.notify(
                member.getUserId(), team.getContestId(), "TEAM_REJECTED",
                "Your team \"" + team.getName() + "\" was not approved."));
        auditService.record(userId, team.getContestId(), "TEAM_REJECTED", team.getName());
        return toTeamView(saved, competition, members);
    }

    private Competition requireCompetition(Long contestId) {
        return competitionRepository.findById(contestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Competition not found."));
    }

    /** 只有仍处于有效状态的报名才需要取消，避免重复取消报错。 */
    private void cancelIfRegistered(Long userId, Long contestId) {
        registrationRepository.findByContestIdAndUserId(contestId, userId)
                .filter(registration -> registration.getStatus() == RegistrationStatus.PENDING
                        || registration.getStatus() == RegistrationStatus.REGISTERED
                        || registration.getStatus() == RegistrationStatus.WAITLIST)
                .ifPresent(registration -> competitionService.cancelRegistration(userId, contestId));
    }

    private ContestTeam requireTeam(Long teamId) {
        return teamRepository.findById(teamId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Team not found."));
    }

    private Competition requireOwnedCompetition(Long userId, Long contestId) {
        if (competitionService.roleOf(userId) != ContestRole.TEACHER) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only teachers can manage teams.");
        }
        Competition competition = requireCompetition(contestId);
        if (!competition.getCreatedBy().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only manage teams of your own competitions.");
        }
        return competition;
    }

    private void requireStudent(Long userId) {
        if (competitionService.roleOf(userId) != ContestRole.STUDENT) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only students can join teams.");
        }
    }

    private String newInviteCode() {
        for (int attempt = 0; attempt < 5; attempt++) {
            String code = UUID.randomUUID().toString().replace("-", "")
                    .substring(0, 8).toUpperCase(Locale.ROOT);
            if (!teamRepository.existsByInviteCodeIgnoreCase(code)) {
                return code;
            }
        }
        throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to generate an invite code.");
    }

    private TeamView toTeamView(ContestTeam team, Competition competition) {
        return toTeamView(team, competition,
                memberRepository.findByTeamIdOrderByJoinedAtAsc(team.getId()));
    }

    private TeamView toTeamView(ContestTeam team, Competition competition, List<ContestTeamMember> members) {
        List<TeamMemberView> memberViews = members.stream()
                .map(member -> new TeamMemberView(
                        String.valueOf(member.getUserId()),
                        displayName(member.getUserId()),
                        userRepository.findUserById(member.getUserId()).map(User::getUsername).orElse(null),
                        member.getUserId().equals(team.getCaptainUserId()),
                        member.getJoinedAt()))
                .toList();
        return new TeamView(
                String.valueOf(team.getId()),
                String.valueOf(team.getContestId()),
                competition == null ? null : competition.getTitle(),
                team.getName(),
                team.getInviteCode(),
                String.valueOf(team.getCaptainUserId()),
                displayName(team.getCaptainUserId()),
                team.getStatus().name(),
                memberViews.size(),
                competition == null ? 4 : competition.effectiveMaxTeamSize(),
                memberViews,
                team.getCreatedAt()
        );
    }

    private String displayName(Long userId) {
        if (userId == null) {
            return "Unknown user";
        }
        return userRepository.findUserById(userId)
                .map(user -> firstNonBlank(user.getNickname(), user.getUsername(), user.getEmail()))
                .orElse("User #" + userId);
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }
}