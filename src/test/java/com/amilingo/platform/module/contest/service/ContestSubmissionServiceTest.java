package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.contest.dto.ContestDtos.JudgeScoreRequest;
import com.amilingo.platform.module.contest.dto.ContestDtos.LeaderboardEntry;
import com.amilingo.platform.module.contest.dto.ContestDtos.SubmissionRequest;
import com.amilingo.platform.module.contest.dto.ContestDtos.SubmissionView;
import com.amilingo.platform.module.contest.entity.Competition;
import com.amilingo.platform.module.contest.entity.ContestJudgeScore;
import com.amilingo.platform.module.contest.entity.ContestSubmission;
import com.amilingo.platform.module.contest.enums.CompetitionStatus;
import com.amilingo.platform.module.contest.enums.ContestRole;
import com.amilingo.platform.module.contest.repository.CompetitionRepository;
import com.amilingo.platform.module.contest.repository.ContestCertificateRepository;
import com.amilingo.platform.module.contest.repository.ContestJudgeAssignmentRepository;
import com.amilingo.platform.module.contest.repository.ContestJudgeScoreRepository;
import com.amilingo.platform.module.contest.repository.ContestJudgingAssignmentRepository;
import com.amilingo.platform.module.contest.repository.ContestRegistrationRepository;
import com.amilingo.platform.module.contest.repository.ContestSubmissionRepository;
import com.amilingo.platform.module.contest.repository.ContestTeamMemberRepository;
import com.amilingo.platform.module.contest.repository.ContestTeamRepository;
import com.amilingo.platform.module.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** 作品提交与排行榜规则测试。 */
class ContestSubmissionServiceTest {

    @Mock
    private ContestSubmissionRepository submissionRepository;
    @Mock
    private ContestJudgeScoreRepository scoreRepository;
    @Mock
    private ContestCertificateRepository certificateRepository;
    @Mock
    private ContestJudgeAssignmentRepository judgeAssignmentRepository;
    @Mock
    private ContestJudgingAssignmentRepository judgingAssignmentRepository;
    @Mock
    private ContestTeamRepository teamRepository;
    @Mock
    private ContestTeamMemberRepository memberRepository;
    @Mock
    private ContestRegistrationRepository registrationRepository;
    @Mock
    private CompetitionRepository competitionRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CompetitionService competitionService;
    @Mock
    private ContestNotificationService notificationService;

    private AutoCloseable mocks;
    private ContestSubmissionService service;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        service = new ContestSubmissionService(
                submissionRepository, scoreRepository, certificateRepository,
                judgeAssignmentRepository, judgingAssignmentRepository,
                teamRepository, memberRepository, registrationRepository,
                competitionRepository, userRepository, competitionService, notificationService);
    }

    @AfterEach
    void tearDown() throws Exception {
        mocks.close();
    }

    @Test
    void leaderboardRanksByAverageScore() {
        Competition competition = Competition.builder()
                .id(1L)
                .title("Writing contest")
                .status(CompetitionStatus.PUBLISHED)
                .resultsPublished(true)
                .build();
        ContestSubmission first = ContestSubmission.builder()
                .id(11L)
                .contestId(1L)
                .userId(2L)
                .title("First")
                .submittedAt(LocalDateTime.now().minusHours(2))
                .build();
        ContestSubmission second = ContestSubmission.builder()
                .id(12L)
                .contestId(1L)
                .userId(3L)
                .title("Second")
                .submittedAt(LocalDateTime.now().minusHours(1))
                .build();
        when(competitionRepository.findById(1L)).thenReturn(Optional.of(competition));
        when(submissionRepository.findByContestIdOrderBySubmittedAtAsc(1L))
                .thenReturn(List.of(first, second));
        when(scoreRepository.findBySubmissionIdIn(any())).thenReturn(List.of(
                score(11L, 90),
                score(11L, 80),
                score(12L, 70)));

        List<LeaderboardEntry> entries = service.leaderboard(9L, 1L);

        assertEquals(2, entries.size());
        assertEquals(11L, Long.parseLong(entries.get(0).submissionId()));
        assertEquals(85, entries.get(0).averageScore());
        assertEquals(2, entries.get(0).scoreCount());
        assertEquals(12L, Long.parseLong(entries.get(1).submissionId()));
        assertEquals(70, entries.get(1).averageScore());
    }

    @Test
    void submitRejectedForUnregisteredStudent() {
        Competition competition = Competition.builder()
                .id(1L)
                .title("Writing contest")
                .status(CompetitionStatus.PUBLISHED)
                .build();
        when(competitionService.roleOf(5L)).thenReturn(ContestRole.STUDENT);
        when(competitionRepository.findById(1L)).thenReturn(Optional.of(competition));
        when(registrationRepository.findByContestIdAndUserId(1L, 5L)).thenReturn(Optional.empty());

        ApiException exception = assertThrows(ApiException.class,
                () -> service.submit(5L, 1L, new SubmissionRequest("Title", "Content", null)));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
    }

    @Test
    void scoringLockedAfterResultsPublished() {
        Competition competition = Competition.builder()
                .id(1L)
                .createdBy(7L)
                .status(CompetitionStatus.PUBLISHED)
                .resultsPublished(true)
                .build();
        ContestSubmission submission = ContestSubmission.builder()
                .id(11L)
                .contestId(1L)
                .userId(2L)
                .build();
        when(competitionRepository.findById(1L)).thenReturn(Optional.of(competition));
        when(submissionRepository.findById(11L)).thenReturn(Optional.of(submission));

        ApiException exception = assertThrows(ApiException.class,
                () -> service.score(7L, 11L, new JudgeScoreRequest(90, null, null, null, "ok")));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
    }

    @Test
    void scoringLockedAfterJudgingDeadline() {
        Competition competition = Competition.builder()
                .id(1L)
                .createdBy(7L)
                .status(CompetitionStatus.PUBLISHED)
                .judgeDeadline(LocalDate.now().minusDays(1))
                .build();
        ContestSubmission submission = ContestSubmission.builder()
                .id(11L)
                .contestId(1L)
                .userId(2L)
                .build();
        when(competitionRepository.findById(1L)).thenReturn(Optional.of(competition));
        when(submissionRepository.findById(11L)).thenReturn(Optional.of(submission));

        ApiException exception = assertThrows(ApiException.class,
                () -> service.score(7L, 11L, new JudgeScoreRequest(90, null, null, null, "ok")));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
    }

    @Test
    void judgeOnlySeesAssignedSubmissions() {
        Competition competition = Competition.builder()
                .id(1L)
                .createdBy(7L)
                .status(CompetitionStatus.PUBLISHED)
                .build();
        ContestSubmission assigned = ContestSubmission.builder()
                .id(11L).contestId(1L).userId(2L).title("Assigned")
                .submittedAt(LocalDateTime.now()).build();
        ContestSubmission other = ContestSubmission.builder()
                .id(12L).contestId(1L).userId(3L).title("Other")
                .submittedAt(LocalDateTime.now()).build();
        when(competitionRepository.findById(1L)).thenReturn(Optional.of(competition));
        when(submissionRepository.findByContestIdOrderBySubmittedAtAsc(1L))
                .thenReturn(List.of(assigned, other));
        when(judgingAssignmentRepository.existsBySubmissionIdAndJudgeUserId(11L, 8L))
                .thenReturn(true);
        when(judgingAssignmentRepository.existsBySubmissionIdAndJudgeUserId(12L, 8L))
                .thenReturn(false);
        when(scoreRepository.findBySubmissionIdIn(any())).thenReturn(List.of());

        List<SubmissionView> views = service.listForTeacher(8L, 1L);

        assertEquals(1, views.size());
        assertEquals("Assigned", views.get(0).title());
    }

    private ContestJudgeScore score(Long submissionId, int value) {
        return ContestJudgeScore.builder()
                .submissionId(submissionId)
                .judgeUserId(99L)
                .score(value)
                .build();
    }
}