package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.contest.entity.Competition;
import com.amilingo.platform.module.contest.entity.ContestTeam;
import com.amilingo.platform.module.contest.enums.CompetitionStatus;
import com.amilingo.platform.module.contest.enums.ContestRole;
import com.amilingo.platform.module.contest.enums.TeamStatus;
import com.amilingo.platform.module.contest.repository.CompetitionRepository;
import com.amilingo.platform.module.contest.repository.ContestRegistrationRepository;
import com.amilingo.platform.module.contest.repository.ContestTeamMemberRepository;
import com.amilingo.platform.module.contest.repository.ContestTeamRepository;
import com.amilingo.platform.module.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

/** 团队赛组队规则测试。 */
class ContestTeamServiceTest {

    @Mock
    private ContestTeamRepository teamRepository;
    @Mock
    private ContestTeamMemberRepository memberRepository;
    @Mock
    private CompetitionRepository competitionRepository;
    @Mock
    private ContestRegistrationRepository registrationRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CompetitionService competitionService;
    @Mock
    private ContestNotificationService notificationService;
    @Mock
    private ContestAuditService auditService;

    private AutoCloseable mocks;
    private ContestTeamService service;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        service = new ContestTeamService(
                teamRepository, memberRepository, competitionRepository, registrationRepository,
                userRepository, competitionService, notificationService, auditService);
    }

    @AfterEach
    void tearDown() throws Exception {
        mocks.close();
    }

    @Test
    void createTeamRejectedForIndividualCompetition() {
        Competition competition = Competition.builder()
                .id(1L)
                .title("Individual contest")
                .status(CompetitionStatus.PUBLISHED)
                .build();
        when(competitionService.roleOf(5L)).thenReturn(ContestRole.STUDENT);
        when(competitionRepository.findById(1L)).thenReturn(Optional.of(competition));

        ApiException exception = assertThrows(ApiException.class,
                () -> service.createTeam(5L, 1L, "Team A"));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
    }

    @Test
    void joinTeamRejectedWhenFull() {
        ContestTeam team = ContestTeam.builder()
                .id(7L)
                .contestId(1L)
                .name("Team A")
                .inviteCode("ABCD1234")
                .captainUserId(2L)
                .status(TeamStatus.FORMING)
                .build();
        Competition competition = Competition.builder()
                .id(1L)
                .title("Team contest")
                .status(CompetitionStatus.PUBLISHED)
                .registrationMode(com.amilingo.platform.module.contest.enums.RegistrationMode.TEAM)
                .maxTeamSize(2)
                .build();
        when(competitionService.roleOf(5L)).thenReturn(ContestRole.STUDENT);
        when(teamRepository.findByInviteCodeIgnoreCase("ABCD1234")).thenReturn(Optional.of(team));
        when(competitionRepository.findById(1L)).thenReturn(Optional.of(competition));
        when(memberRepository.existsByContestIdAndUserId(1L, 5L)).thenReturn(false);
        when(memberRepository.countByTeamId(7L)).thenReturn(2L);

        ApiException exception = assertThrows(ApiException.class,
                () -> service.joinTeam(5L, "ABCD1234"));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
    }
}