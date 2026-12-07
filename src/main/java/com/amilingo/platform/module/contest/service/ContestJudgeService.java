package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.contest.dto.ContestDtos.JudgeView;
import com.amilingo.platform.module.contest.entity.Competition;
import com.amilingo.platform.module.contest.entity.ContestJudgeAssignment;
import com.amilingo.platform.module.contest.entity.ContestJudgingAssignment;
import com.amilingo.platform.module.contest.entity.ContestSubmission;
import com.amilingo.platform.module.contest.enums.ContestRole;
import com.amilingo.platform.module.contest.repository.CompetitionRepository;
import com.amilingo.platform.module.contest.repository.ContestJudgeAssignmentRepository;
import com.amilingo.platform.module.contest.repository.ContestJudgingAssignmentRepository;
import com.amilingo.platform.module.contest.repository.ContestSubmissionRepository;
import com.amilingo.platform.module.user.entity.user.User;
import com.amilingo.platform.module.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 比赛评委分配。只有比赛发布者可以管理评委。 */
@Service
public class ContestJudgeService {

    private final ContestJudgeAssignmentRepository assignmentRepository;
    private final ContestJudgingAssignmentRepository judgingAssignmentRepository;
    private final ContestSubmissionRepository submissionRepository;
    private final CompetitionRepository competitionRepository;
    private final UserRepository userRepository;
    private final CompetitionService competitionService;

    public ContestJudgeService(ContestJudgeAssignmentRepository assignmentRepository,
                               ContestJudgingAssignmentRepository judgingAssignmentRepository,
                               ContestSubmissionRepository submissionRepository,
                               CompetitionRepository competitionRepository,
                               UserRepository userRepository,
                               CompetitionService competitionService) {
        this.assignmentRepository = assignmentRepository;
        this.judgingAssignmentRepository = judgingAssignmentRepository;
        this.submissionRepository = submissionRepository;
        this.competitionRepository = competitionRepository;
        this.userRepository = userRepository;
        this.competitionService = competitionService;
    }

    /** 某份作品的评委列表。 */
    @Transactional(readOnly = true)
    public List<JudgeView> listForSubmission(Long userId, Long submissionId) {
        requireSubmissionOwner(userId, submissionId);
        return judgingAssignmentRepository.findBySubmissionIdOrderByCreatedAtAsc(submissionId).stream()
                .map(assignment -> toView(assignment.getJudgeUserId(), assignment.getCreatedAt()))
                .toList();
    }

    /** 把一份作品分配给某位老师评分。 */
    @Transactional
    public JudgeView assignToSubmission(Long userId, Long submissionId, String username) {
        requireSubmissionOwner(userId, submissionId);
        String value = username.trim();
        User judge = userRepository.findUserByUsername(value)
                .or(() -> userRepository.findUserByEmail(value))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found: " + value));
        if (competitionService.roleOf(judge.getId()) != ContestRole.TEACHER) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Only teacher accounts can be assigned as judges.");
        }
        if (judgingAssignmentRepository.existsBySubmissionIdAndJudgeUserId(submissionId, judge.getId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This judge is already assigned.");
        }
        ContestJudgingAssignment assignment = ContestJudgingAssignment.builder()
                .submissionId(submissionId)
                .judgeUserId(judge.getId())
                .assignedBy(userId)
                .build();
        ContestJudgingAssignment saved = judgingAssignmentRepository.save(assignment);
        return toView(saved.getJudgeUserId(), saved.getCreatedAt());
    }

    @Transactional
    public void removeFromSubmission(Long userId, Long submissionId, Long judgeUserId) {
        requireSubmissionOwner(userId, submissionId);
        judgingAssignmentRepository.deleteBySubmissionIdAndJudgeUserId(submissionId, judgeUserId);
    }

    @Transactional(readOnly = true)
    public List<JudgeView> list(Long userId, Long contestId) {
        requireOwner(userId, contestId);
        return assignmentRepository.findByContestIdOrderByCreatedAtAsc(contestId).stream()
                .map(this::toView)
                .toList();
    }

    @Transactional
    public JudgeView add(Long userId, Long contestId, String username) {
        requireOwner(userId, contestId);
        String value = username.trim();
        User judge = userRepository.findUserByUsername(value)
                .or(() -> userRepository.findUserByEmail(value))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found: " + value));
        if (judge.getId().equals(userId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You are already the organizer.");
        }
        if (competitionService.roleOf(judge.getId()) != ContestRole.TEACHER) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Only teacher accounts can be assigned as judges.");
        }
        if (assignmentRepository.existsByContestIdAndJudgeUserId(contestId, judge.getId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This judge is already assigned.");
        }
        ContestJudgeAssignment assignment = ContestJudgeAssignment.builder()
                .contestId(contestId)
                .judgeUserId(judge.getId())
                .createdBy(userId)
                .build();
        return toView(assignmentRepository.save(assignment));
    }

    @Transactional
    public void remove(Long userId, Long contestId, Long judgeUserId) {
        requireOwner(userId, contestId);
        assignmentRepository.deleteByContestIdAndJudgeUserId(contestId, judgeUserId);
    }

    private Competition requireOwner(Long userId, Long contestId) {
        if (competitionService.roleOf(userId) != ContestRole.TEACHER) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only teachers can manage judges.");
        }
        Competition competition = competitionRepository.findById(contestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Competition not found."));
        if (!competition.getCreatedBy().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "You can only manage judges of your own competitions.");
        }
        return competition;
    }

    private ContestSubmission requireSubmissionOwner(Long userId, Long submissionId) {
        ContestSubmission submission = submissionRepository.findById(submissionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Submission not found."));
        Competition competition = competitionRepository.findById(submission.getContestId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Competition not found."));
        if (!competition.getCreatedBy().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "Only the organizer can assign judges to submissions.");
        }
        return submission;
    }

    private JudgeView toView(ContestJudgeAssignment assignment) {
        return toView(assignment.getJudgeUserId(), assignment.getCreatedAt());
    }

    private JudgeView toView(Long judgeUserId, java.time.LocalDateTime createdAt) {
        User user = userRepository.findUserById(judgeUserId).orElse(null);
        return new JudgeView(
                String.valueOf(judgeUserId),
                displayName(user),
                user == null ? null : user.getUsername(),
                createdAt);
    }

    private String displayName(User user) {
        if (user == null) {
            return "Unknown judge";
        }
        if (user.getNickname() != null && !user.getNickname().isBlank()) {
            return user.getNickname();
        }
        if (user.getUsername() != null && !user.getUsername().isBlank()) {
            return user.getUsername();
        }
        return user.getEmail();
    }
}