package com.amilingo.platform.module.contest.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.contest.dto.ContestDtos.JudgeScoreRequest;
import com.amilingo.platform.module.contest.dto.ContestDtos.LeaderboardEntry;
import com.amilingo.platform.module.contest.dto.ContestDtos.SubmissionRequest;
import com.amilingo.platform.module.contest.dto.ContestDtos.SubmissionView;
import com.amilingo.platform.module.contest.entity.Competition;
import com.amilingo.platform.module.contest.entity.ContestCertificate;
import com.amilingo.platform.module.contest.entity.ContestJudgeScore;
import com.amilingo.platform.module.contest.entity.ContestRegistration;
import com.amilingo.platform.module.contest.entity.ContestSubmission;
import com.amilingo.platform.module.contest.entity.ContestTeam;
import com.amilingo.platform.module.contest.entity.ContestTeamMember;
import com.amilingo.platform.module.contest.enums.CompetitionStatus;
import com.amilingo.platform.module.contest.enums.ContestRole;
import com.amilingo.platform.module.contest.enums.RegistrationStatus;
import com.amilingo.platform.module.contest.enums.SubmissionStatus;
import com.amilingo.platform.module.contest.enums.TeamStatus;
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
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** 竞赛作品提交、评委打分与排行榜。 */
@Service
public class ContestSubmissionService {

    private final ContestSubmissionRepository submissionRepository;
    private final ContestJudgeScoreRepository scoreRepository;
    private final ContestCertificateRepository certificateRepository;
    private final ContestJudgeAssignmentRepository judgeAssignmentRepository;
    private final ContestJudgingAssignmentRepository judgingAssignmentRepository;
    private final ContestTeamRepository teamRepository;
    private final ContestTeamMemberRepository memberRepository;
    private final ContestRegistrationRepository registrationRepository;
    private final CompetitionRepository competitionRepository;
    private final UserRepository userRepository;
    private final CompetitionService competitionService;
    private final ContestNotificationService notificationService;

    public ContestSubmissionService(ContestSubmissionRepository submissionRepository,
                                    ContestJudgeScoreRepository scoreRepository,
                                    ContestCertificateRepository certificateRepository,
                                    ContestJudgeAssignmentRepository judgeAssignmentRepository,
                                    ContestJudgingAssignmentRepository judgingAssignmentRepository,
                                    ContestTeamRepository teamRepository,
                                    ContestTeamMemberRepository memberRepository,
                                    ContestRegistrationRepository registrationRepository,
                                    CompetitionRepository competitionRepository,
                                    UserRepository userRepository,
                                    CompetitionService competitionService,
                                    ContestNotificationService notificationService) {
        this.submissionRepository = submissionRepository;
        this.scoreRepository = scoreRepository;
        this.certificateRepository = certificateRepository;
        this.judgeAssignmentRepository = judgeAssignmentRepository;
        this.judgingAssignmentRepository = judgingAssignmentRepository;
        this.teamRepository = teamRepository;
        this.memberRepository = memberRepository;
        this.registrationRepository = registrationRepository;
        this.competitionRepository = competitionRepository;
        this.userRepository = userRepository;
        this.competitionService = competitionService;
        this.notificationService = notificationService;
    }

    /** 当前用户在某场比赛中的作品；未提交时返回 null。 */
    @Transactional(readOnly = true)
    public SubmissionView mySubmission(Long userId, Long contestId) {
        Competition competition = requireCompetition(contestId);
        return submissionRepository.findByContestIdAndUserId(contestId, userId)
                .map(submission -> toView(submission, competition,
                        scoreRepository.findBySubmissionId(submission.getId()), null))
                .orElse(null);
    }

    /** 提交或更新作品。个人赛每人一份，团队赛仅队长可提交。 */
    @Transactional
    public SubmissionView submit(Long userId, Long contestId, SubmissionRequest request) {
        requireStudent(userId);
        Competition competition = requireCompetition(contestId);
        if (competition.getStatus() == CompetitionStatus.DRAFT
                || competition.getStatus() == CompetitionStatus.CANCELLED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This competition is not open for submissions.");
        }
        if (competition.getSubmissionDeadline() != null
                && competition.getSubmissionDeadline().isBefore(LocalDate.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The submission deadline has passed.");
        }
        ContestRegistration registration = registrationRepository
                .findByContestIdAndUserId(contestId, userId)
                .filter(item -> item.getStatus() == RegistrationStatus.REGISTERED)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN,
                        "Only confirmed participants can submit work."));

        Long teamId = null;
        if (competition.isTeamMode()) {
            ContestTeamMember member = memberRepository.findByContestIdAndUserId(contestId, userId)
                    .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST,
                            "Join a team before submitting."));
            ContestTeam team = teamRepository.findById(member.getTeamId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Team not found."));
            if (!team.getCaptainUserId().equals(userId)) {
                throw new ApiException(HttpStatus.FORBIDDEN,
                        "Only the team captain can submit work for the team.");
            }
            if (team.getStatus() == TeamStatus.REJECTED || team.getStatus() == TeamStatus.CANCELLED) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "This team is not eligible to submit.");
            }
            teamId = team.getId();
        }
        if (isBlank(request.content()) && isBlank(request.link())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Please provide the work content or a link.");
        }

        ContestSubmission submission = submissionRepository
                .findByContestIdAndUserId(contestId, userId)
                .orElse(null);
        boolean created = submission == null;
        if (created) {
            submission = ContestSubmission.builder()
                    .contestId(contestId)
                    .userId(userId)
                    .build();
        }
        submission.setTeamId(teamId);
        submission.setTitle(request.title().trim());
        submission.setContent(trimToNull(request.content()));
        submission.setLink(trimToNull(request.link()));
        boolean scored = submission.getId() != null
                && !scoreRepository.findBySubmissionId(submission.getId()).isEmpty();
        submission.setStatus(scored ? SubmissionStatus.SCORED : SubmissionStatus.SUBMITTED);
        ContestSubmission saved = submissionRepository.save(submission);

        if (created && competition.getCreatedBy() != null
                && !competition.getCreatedBy().equals(userId)) {
            String label = teamId == null
                    ? displayName(userId)
                    : teamRepository.findById(teamId).map(ContestTeam::getName).orElse(displayName(userId));
            notificationService.notify(competition.getCreatedBy(), contestId, "NEW_SUBMISSION",
                    "New competition submission from " + label + " for \"" + competition.getTitle() + "\".");
        }
        return toView(saved, competition, scoreRepository.findBySubmissionId(saved.getId()), null);
    }

    /** 老师查看某场比赛的全部作品，并附带自己的评分。 */
    @Transactional(readOnly = true)
    public List<SubmissionView> listForTeacher(Long userId, Long contestId) {
        Competition competition = requireCompetition(contestId);
        boolean owner = java.util.Objects.equals(competition.getCreatedBy(), userId);
        boolean anonymous = competition.isBlindReview() && !owner;
        List<ContestSubmission> submissions =
                submissionRepository.findByContestIdOrderBySubmittedAtAsc(contestId);
        if (!owner) {
            // 评委只能看到分配给自己的作品。
            submissions = submissions.stream()
                    .filter(submission -> judgingAssignmentRepository
                            .existsBySubmissionIdAndJudgeUserId(submission.getId(), userId))
                    .toList();
        }
        Map<Long, List<ContestJudgeScore>> scores = scoresBySubmission(
                submissions.stream().map(ContestSubmission::getId).toList());
        return submissions.stream()
                .map(submission -> toView(submission, competition,
                        scores.getOrDefault(submission.getId(), List.of()), userId))
                .map(view -> anonymous ? anonymize(view) : view)
                .toList();
    }

    /** 评委对作品打分；同一评委重复提交会覆盖旧分数。 */
    @Transactional
    public SubmissionView score(Long userId, Long submissionId, JudgeScoreRequest request) {
        ContestSubmission submission = submissionRepository.findById(submissionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Submission not found."));
        Competition competition = requireCompetition(submission.getContestId());
        boolean owner = java.util.Objects.equals(competition.getCreatedBy(), userId);
        boolean assigned = judgingAssignmentRepository
                .existsBySubmissionIdAndJudgeUserId(submissionId, userId);
        if (!owner && !assigned) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "You are not assigned to review this submission.");
        }
        if (competition.isResultsPublished()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Results are published; scoring is locked.");
        }
        if (competition.getJudgeDeadline() != null
                && competition.getJudgeDeadline().isBefore(LocalDate.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The judging deadline has passed.");
        }

        ContestJudgeScore score = scoreRepository
                .findBySubmissionIdAndJudgeUserId(submissionId, userId)
                .orElseGet(() -> ContestJudgeScore.builder()
                        .submissionId(submissionId)
                        .judgeUserId(userId)
                        .build());
        score.setScore(computeOverall(request));
        score.setContentScore(request.contentScore());
        score.setCreativityScore(request.creativityScore());
        score.setExpressionScore(request.expressionScore());
        score.setComment(trimToNull(request.comment()));
        scoreRepository.save(score);

        submission.setStatus(SubmissionStatus.SCORED);
        submissionRepository.save(submission);
        notificationService.notify(submission.getUserId(), submission.getContestId(), "SUBMISSION_SCORED",
                "Your submission for \"" + competition.getTitle() + "\" received "
                        + score.getScore() + "/100.");
        return toView(submission, competition, scoreRepository.findBySubmissionId(submissionId), userId);
    }

    /** 公开排行榜：按平均分从高到低排列，未评分作品排在最后。 */
    @Transactional(readOnly = true)
    public List<LeaderboardEntry> leaderboard(Long userId, Long contestId) {
        Competition competition = requireCompetition(contestId);
        if (competition.getStatus() == CompetitionStatus.DRAFT) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Competition not found.");
        }
        if (competition.getStatus() == CompetitionStatus.CANCELLED) {
            return List.of();
        }
        boolean owner = java.util.Objects.equals(competition.getCreatedBy(), userId);
        // 结果未发布时只允许主办老师查看实时榜单。
        if (!competition.isResultsPublished() && !owner) {
            return List.of();
        }
        List<ContestSubmission> submissions =
                submissionRepository.findByContestIdOrderBySubmittedAtAsc(contestId);
        Map<Long, List<ContestJudgeScore>> scores = scoresBySubmission(
                submissions.stream().map(ContestSubmission::getId).toList());
        Map<Long, String> teamNames = teamNames(submissions);

        List<SubmissionView> views = submissions.stream()
                .map(submission -> toView(submission, competition,
                        scores.getOrDefault(submission.getId(), List.of()), null, teamNames))
                .sorted(Comparator
                        .comparingInt(SubmissionView::averageScore).reversed()
                        .thenComparing(SubmissionView::submittedAt))
                .toList();
        List<LeaderboardEntry> entries = new ArrayList<>();
        for (int index = 0; index < views.size(); index++) {
            SubmissionView view = views.get(index);
            entries.add(new LeaderboardEntry(
                    index + 1,
                    view.id(),
                    view.title(),
                    view.ownerName(),
                    view.teamName(),
                    view.award(),
                    view.averageScore(),
                    view.scoreCount(),
                    view.submittedAt()));
        }
        return entries;
    }

    /** 老师发布或撤回比赛结果。 */
    @Transactional
    public void publishResults(Long userId, Long contestId, boolean published) {
        Competition competition = requireOwnedCompetition(userId, contestId);
        competition.setResultsPublished(published);
        competitionRepository.save(competition);
        if (published) {
            registrationRepository.findByContestIdAndStatusInOrderByCreatedAtAsc(contestId,
                            List.of(RegistrationStatus.REGISTERED, RegistrationStatus.WAITLIST))
                    .forEach(registration -> notificationService.notify(
                            registration.getUserId(), contestId, "RESULTS_PUBLISHED",
                            "Results for \"" + competition.getTitle() + "\" have been published."));
        }
    }

    /** 老师给作品设置奖项；空值表示清除奖项。 */
    @Transactional
    public SubmissionView setAward(Long userId, Long submissionId, String award) {
        ContestSubmission submission = submissionRepository.findById(submissionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Submission not found."));
        Competition competition = requireOwnedCompetition(userId, submission.getContestId());
        String normalized = normalizeAward(award);
        submission.setAward(normalized);
        ContestSubmission saved = submissionRepository.save(submission);
        return toView(saved, competition, scoreRepository.findBySubmissionId(submissionId), userId);
    }

    /** 为参赛者签发（或复用）证书，团队赛所有成员都可领取。 */
    @Transactional
    public String certificateHtml(Long userId, Long contestId) {
        Competition competition = requireCompetition(contestId);
        if (!competition.isResultsPublished()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Results have not been published yet.");
        }
        ContestSubmission submission = resolveCertificateSubmission(competition, userId);
        ContestCertificate certificate = certificateRepository
                .findByContestIdAndUserId(contestId, userId)
                .orElseGet(() -> certificateRepository.save(ContestCertificate.builder()
                        .code(newCertificateCode())
                        .contestId(contestId)
                        .submissionId(submission.getId())
                        .userId(userId)
                        .teamId(submission.getTeamId())
                        .award(submission.getAward())
                        .build()));
        return renderCertificate(competition, certificate);
    }

    /** 公开证书校验页：按证书编号查看证书内容。 */
    @Transactional(readOnly = true)
    public String certificateByCode(String code) {
        ContestCertificate certificate = certificateRepository.findByCodeIgnoreCase(code.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Certificate not found."));
        Competition competition = requireCompetition(certificate.getContestId());
        return renderCertificate(competition, certificate);
    }

    private ContestSubmission resolveCertificateSubmission(Competition competition, Long userId) {
        ContestSubmission direct = submissionRepository
                .findByContestIdAndUserId(competition.getId(), userId)
                .orElse(null);
        if (direct != null) {
            return direct;
        }
        if (competition.isTeamMode()) {
            ContestTeamMember member = memberRepository
                    .findByContestIdAndUserId(competition.getId(), userId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                            "You did not participate in this competition."));
            return submissionRepository
                    .findByContestIdAndTeamId(competition.getId(), member.getTeamId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                            "No team submission was found for this competition."));
        }
        throw new ApiException(HttpStatus.NOT_FOUND,
                "You do not have a submission for this competition.");
    }

    private String renderCertificate(Competition competition, ContestCertificate certificate) {
        String recipient = displayName(certificate.getUserId());
        String teamLine = "";
        if (certificate.getTeamId() != null) {
            String teamName = teamRepository.findById(certificate.getTeamId())
                    .map(ContestTeam::getName)
                    .orElse("");
            if (!teamName.isBlank()) {
                teamLine = "<p>Team: <strong>" + escapeHtml(teamName) + "</strong></p>";
            }
        }
        String award = awardLabel(certificate.getAward());
        String verifyUrl = "/api/v1/contest/certificates/" + certificate.getCode();
        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="utf-8" />
                  <title>Certificate %s</title>
                  <style>
                    body { margin: 0; padding: 40px; font-family: Georgia, "Times New Roman", serif;
                           background: #f6f3ea; color: #1f2e27; }
                    .certificate { max-width: 900px; margin: 0 auto; padding: 64px 72px;
                           border: 12px double #0d6b4f; background: #fffdf7; text-align: center; }
                    .eyebrow { letter-spacing: .32em; font-size: 12px; color: #0d6b4f; text-transform: uppercase; }
                    h1 { font-size: 42px; margin: 18px 0 8px; }
                    .recipient { font-size: 34px; margin: 28px 0 8px; color: #0d6b4f; }
                    .award { font-size: 22px; font-weight: bold; margin: 8px 0 24px; }
                    p { font-size: 16px; line-height: 1.7; margin: 6px 0; }
                    .verify { margin-top: 30px; font-size: 12px; color: #4d5b54; }
                    .verify a { color: #0d6b4f; }
                    .meta { margin-top: 40px; display: flex; justify-content: space-between; font-size: 13px;
                           color: #4d5b54; }
                    @media print { body { background: #fff; padding: 0; } .certificate { border-color: #0d6b4f; } }
                  </style>
                </head>
                <body>
                  <div class="certificate">
                    <div class="eyebrow">AmiLingo Contest</div>
                    <h1>Certificate of Achievement</h1>
                    <p>This certificate is presented to</p>
                    <div class="recipient">%s</div>
                    %s
                    <div class="award">%s</div>
                    <p>for participation in <strong>%s</strong>.</p>
                    <p>%s</p>
                    <div class="verify">
                      Certificate ID: <strong>%s</strong> · Verify at
                      <a href="%s">%s</a>
                    </div>
                    <div class="meta">
                      <span>Issued by AmiLingo Academic Center</span>
                      <span>%s</span>
                    </div>
                  </div>
                </body>
                </html>
                """.formatted(
                escapeHtml(certificate.getCode()),
                escapeHtml(recipient),
                teamLine,
                escapeHtml(award),
                escapeHtml(competition.getTitle()),
                competition.getContestDate() == null
                        ? "" : "Competition date: " + escapeHtml(String.valueOf(competition.getContestDate())),
                escapeHtml(certificate.getCode()),
                escapeHtml(verifyUrl),
                escapeHtml(verifyUrl),
                certificate.getIssuedAt() == null
                        ? LocalDate.now() : certificate.getIssuedAt().toLocalDate());
    }

    private String newCertificateCode() {
        for (int attempt = 0; attempt < 5; attempt++) {
            String code = UUID.randomUUID().toString().replace("-", "")
                    .substring(0, 12).toUpperCase(java.util.Locale.ROOT);
            if (certificateRepository.findByCodeIgnoreCase(code).isEmpty()) {
                return code;
            }
        }
        throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to issue a certificate.");
    }

    private String normalizeAward(String award) {
        if (award == null || award.isBlank()) {
            return null;
        }
        String value = award.trim().toUpperCase(java.util.Locale.ROOT);
        if (!List.of("GOLD", "SILVER", "BRONZE", "HONORABLE", "PARTICIPATION").contains(value)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported award.");
        }
        return value;
    }

    private String awardLabel(String award) {
        if (award == null || award.isBlank()) {
            return "Participation";
        }
        return switch (award) {
            case "GOLD" -> "Gold Award";
            case "SILVER" -> "Silver Award";
            case "BRONZE" -> "Bronze Award";
            case "HONORABLE" -> "Honorable Mention";
            case "PARTICIPATION" -> "Participation";
            default -> award;
        };
    }

    private String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private Map<Long, List<ContestJudgeScore>> scoresBySubmission(List<Long> submissionIds) {
        if (submissionIds.isEmpty()) {
            return Map.of();
        }
        return scoreRepository.findBySubmissionIdIn(submissionIds).stream()
                .collect(Collectors.groupingBy(ContestJudgeScore::getSubmissionId));
    }

    private Map<Long, String> teamNames(List<ContestSubmission> submissions) {
        List<Long> teamIds = submissions.stream()
                .map(ContestSubmission::getTeamId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();
        if (teamIds.isEmpty()) {
            return Map.of();
        }
        return teamRepository.findAllById(teamIds).stream()
                .collect(Collectors.toMap(ContestTeam::getId, ContestTeam::getName));
    }

    private SubmissionView toView(ContestSubmission submission, Competition competition,
                                  List<ContestJudgeScore> scores, Long judgeUserId) {
        return toView(submission, competition, scores, judgeUserId, teamNames(List.of(submission)));
    }

    private SubmissionView toView(ContestSubmission submission, Competition competition,
                                  List<ContestJudgeScore> scores, Long judgeUserId,
                                  Map<Long, String> teamNames) {
        int average = scores.isEmpty() ? 0 : (int) Math.round(scores.stream()
                .mapToInt(ContestJudgeScore::getScore)
                .average()
                .orElse(0));
        ContestJudgeScore mine = judgeUserId == null ? null : scores.stream()
                .filter(score -> judgeUserId.equals(score.getJudgeUserId()))
                .findFirst()
                .orElse(null);
        return new SubmissionView(
                String.valueOf(submission.getId()),
                String.valueOf(submission.getContestId()),
                competition == null ? null : competition.getTitle(),
                submission.getTitle(),
                submission.getContent(),
                submission.getLink(),
                String.valueOf(submission.getUserId()),
                displayName(submission.getUserId()),
                submission.getTeamId() == null ? null : String.valueOf(submission.getTeamId()),
                submission.getTeamId() == null ? null : teamNames.get(submission.getTeamId()),
                submission.getStatus() == null
                        ? SubmissionStatus.SUBMITTED.name()
                        : submission.getStatus().name(),
                submission.getAward(),
                average,
                scores.size(),
                mine == null ? null : mine.getScore(),
                mine == null ? null : mine.getComment(),
                mine == null ? null : mine.getContentScore(),
                mine == null ? null : mine.getCreativityScore(),
                mine == null ? null : mine.getExpressionScore(),
                submission.getSubmittedAt(),
                submission.getUpdatedAt()
        );
    }

    private SubmissionView anonymize(SubmissionView view) {
        return new SubmissionView(
                view.id(),
                view.contestId(),
                view.contestTitle(),
                view.title(),
                view.content(),
                view.link(),
                null,
                "Anonymous entry",
                null,
                view.teamId() == null ? null : "Anonymous team",
                view.status(),
                view.award(),
                view.averageScore(),
                view.scoreCount(),
                view.myScore(),
                view.myComment(),
                view.myContentScore(),
                view.myCreativityScore(),
                view.myExpressionScore(),
                view.submittedAt(),
                view.updatedAt()
        );
    }

    private int computeOverall(JudgeScoreRequest request) {
        if (request.score() != null) {
            return request.score();
        }
        List<Integer> dimensions = java.util.stream.Stream.of(
                        request.contentScore(), request.creativityScore(), request.expressionScore())
                .filter(java.util.Objects::nonNull)
                .toList();
        if (dimensions.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Please provide an overall score or at least one dimension score.");
        }
        return (int) Math.round(dimensions.stream().mapToInt(Integer::intValue).average().orElse(0));
    }

    private Competition requireCompetition(Long contestId) {
        return competitionRepository.findById(contestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Competition not found."));
    }

    private Competition requireOwnedCompetition(Long userId, Long contestId) {
        if (competitionService.roleOf(userId) != ContestRole.TEACHER) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only teachers can review submissions.");
        }
        Competition competition = requireCompetition(contestId);
        if (!competition.getCreatedBy().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "You can only review submissions of your own competitions.");
        }
        return competition;
    }

    /** 主办老师或被分配的评委都可以查看与打分。 */
    private Competition requireReviewer(Long userId, Long contestId) {
        Competition competition = requireCompetition(contestId);
        boolean owner = java.util.Objects.equals(competition.getCreatedBy(), userId);
        boolean assigned = judgeAssignmentRepository.existsByContestIdAndJudgeUserId(contestId, userId);
        if (!owner && !assigned) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "Only the organizer or assigned judges can review submissions.");
        }
        return competition;
    }

    private void requireStudent(Long userId) {
        if (competitionService.roleOf(userId) != ContestRole.STUDENT) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only students can submit work.");
        }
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

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}