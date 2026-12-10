package com.amilingo.platform.module.contest.dto;

import com.amilingo.platform.module.contest.enums.ContestRole;
import com.amilingo.platform.module.contest.enums.RegistrationMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 竞赛区对外传输对象，ID 统一以字符串返回，避免前端精度丢失。 */
public final class ContestDtos {

    private ContestDtos() {
    }

    public record ProfileView(
            String userId,
            String role,
            String displayName,
            boolean roleSwitchEnabled
    ) {
    }

    public record UpdateProfileRequest(
            @NotNull(message = "Role is required") ContestRole role
    ) {
    }

    public record CompetitionRequest(
            @NotBlank(message = "Title is required")
            @Size(max = 200, message = "Title must be at most 200 characters") String title,
            @Size(max = 64, message = "Category must be at most 64 characters") String category,
            @Size(max = 200, message = "Organizer must be at most 200 characters") String organizer,
            @Size(max = 200, message = "Location must be at most 200 characters") String location,
            LocalDate contestDate,
            LocalDate registrationDeadline,
            LocalDate cancellationDeadline,
            @Min(value = 0, message = "Capacity cannot be negative")
            @Max(value = 1_000_000, message = "Capacity is too large") Integer capacity,
            @Size(max = 200, message = "Contact must be at most 200 characters") String contact,
            @Size(max = 4_000, message = "Description must be at most 4000 characters") String description,
            @Size(max = 20_000, message = "Report must be at most 20000 characters") String article,
            /** true 表示报名后需要老师审核通过。 */
            Boolean requiresApproval,
            /** 报名方式：INDIVIDUAL（默认）或 TEAM。 */
            RegistrationMode registrationMode,
            /** 团队赛每队最大人数，个人赛忽略。 */
            @Min(value = 2, message = "Team size must be at least 2")
            @Max(value = 50, message = "Team size is too large") Integer maxTeamSize,
            /** 作品提交截止日期，可为空。 */
            LocalDate submissionDeadline,
            /** 是否开启盲评。 */
            Boolean blindReview,
            /** 评分截止日期，可为空。 */
            LocalDate judgeDeadline,
            /** true 表示仅保存为草稿，暂不向学生公开。 */
            Boolean draft
    ) {
    }

    public record CompetitionView(
            String id,
            String title,
            String category,
            String organizer,
            String location,
            LocalDate contestDate,
            LocalDate registrationDeadline,
            LocalDate cancellationDeadline,
            Integer capacity,
            long registeredCount,
            long waitlistCount,
            boolean requiresApproval,
            String registrationMode,
            Integer maxTeamSize,
            LocalDate submissionDeadline,
            boolean resultsPublished,
            boolean blindReview,
            LocalDate judgeDeadline,
            String contact,
            String description,
            String article,
            String createdBy,
            String createdByName,
            boolean mine,
            boolean registeredByMe,
            boolean waitlistedByMe,
            String myRegistrationStatus,
            boolean full,
            boolean deadlinePassed,
            boolean ended,
            String status,
            LocalDateTime createdAt
    ) {
    }

    public record RegistrationView(
            String id,
            String contestId,
            String contestTitle,
            String category,
            String organizer,
            LocalDate contestDate,
            LocalDate registrationDeadline,
            LocalDate cancellationDeadline,
            String status,
            LocalDateTime createdAt
    ) {
    }

    public record ContestantView(
            String userId,
            String displayName,
            String username,
            String status,
            LocalDateTime registeredAt
    ) {
    }

    public record AiReportRequest(
            @NotBlank(message = "Title is required")
            @Size(max = 200, message = "Title must be at most 200 characters") String title,
            @Size(max = 64) String category,
            @Size(max = 200) String organizer,
            @Size(max = 200) String location,
            LocalDate contestDate,
            LocalDate registrationDeadline,
            @Min(value = 0, message = "Capacity cannot be negative") Integer capacity,
            @Size(max = 200) String contact,
            @Size(max = 4_000, message = "Description must be at most 4000 characters") String description,
            String model,
            /** en / zh — output language. */
            String language,
            /** formal / friendly / energetic — writing tone. */
            String tone,
            /** short / medium / long — approximate length. */
            String length
    ) {
    }

    public record AiReportView(
            String article,
            boolean fallback
    ) {
    }

    public record ArticleVersionView(
            String id,
            String article,
            String createdBy,
            LocalDateTime createdAt
    ) {
    }

    public record CompetitionPage(
            List<CompetitionView> items,
            long total,
            int page,
            int size,
            List<String> categories
    ) {
    }

    public record AiModelView(
            java.util.List<String> models,
            String defaultModel
    ) {
    }

    public record NotificationView(
            String id,
            String contestId,
            String type,
            String message,
            boolean read,
            LocalDateTime createdAt
    ) {
    }

    public record NotificationSummary(
            List<NotificationView> items,
            long unread
    ) {
    }

    public record AuditLogView(
            String id,
            String action,
            String detail,
            String actorName,
            LocalDateTime createdAt
    ) {
    }

    // ---------- 考试场次与考位订阅 ----------

    public record ExamEventRequest(
            @NotBlank(message = "Exam name is required") @Size(max = 200) String name,
            @NotBlank(message = "Exam type is required") @Size(max = 32) String examType,
            @Size(max = 64) String region,
            @NotNull(message = "Test date is required") LocalDate testDate,
            LocalDate registrationDeadline,
            @Min(value = 0, message = "Seats cannot be negative") Integer seatsTotal,
            @Min(value = 0, message = "Seats cannot be negative") Integer seatsLeft,
            @Size(max = 16) String status
    ) {
    }

    public record ExamEventView(
            Long id,
            String name,
            String examType,
            String region,
            LocalDate testDate,
            LocalDate registrationDeadline,
            Integer seatsTotal,
            Integer seatsLeft,
            String status
    ) {
    }

    public record SeatSubscriptionView(
            Long id,
            Long eventId,
            boolean active,
            LocalDateTime createdAt
    ) {
    }

    // ---------- 团队赛 ----------

    public record TeamRequest(
            @NotBlank(message = "Team name is required")
            @Size(max = 100, message = "Team name must be at most 100 characters") String name
    ) {
    }

    public record JoinTeamRequest(
            @NotBlank(message = "Invite code is required")
            @Size(max = 16, message = "Invite code is too long") String inviteCode
    ) {
    }

    public record TeamMemberView(
            String userId,
            String displayName,
            String username,
            boolean captain,
            LocalDateTime joinedAt
    ) {
    }

    public record TeamView(
            String id,
            String contestId,
            String contestTitle,
            String name,
            String inviteCode,
            String captainUserId,
            String captainName,
            String status,
            int memberCount,
            int maxTeamSize,
            List<TeamMemberView> members,
            LocalDateTime createdAt
    ) {
    }

    // ---------- 作品提交与评审 ----------

    public record SubmissionRequest(
            @NotBlank(message = "Submission title is required")
            @Size(max = 200, message = "Title must be at most 200 characters") String title,
            @Size(max = 50_000, message = "Content is too long") String content,
            @Size(max = 500, message = "Link is too long") String link
    ) {
    }

    public record JudgeScoreRequest(
            @Min(value = 0, message = "Score cannot be negative")
            @Max(value = 100, message = "Score cannot exceed 100") Integer score,
            @Min(value = 0, message = "Content score cannot be negative")
            @Max(value = 100, message = "Content score cannot exceed 100") Integer contentScore,
            @Min(value = 0, message = "Creativity score cannot be negative")
            @Max(value = 100, message = "Creativity score cannot exceed 100") Integer creativityScore,
            @Min(value = 0, message = "Expression score cannot be negative")
            @Max(value = 100, message = "Expression score cannot exceed 100") Integer expressionScore,
            @Size(max = 2_000, message = "Comment is too long") String comment
    ) {
    }

    public record AddJudgeRequest(
            @NotBlank(message = "Username is required")
            @Size(max = 100, message = "Username is too long") String username
    ) {
    }

    public record JudgeView(
            String userId,
            String displayName,
            String username,
            LocalDateTime createdAt
    ) {
    }

    public record AwardRequest(
            @Size(max = 32, message = "Award is too long") String award
    ) {
    }

    public record SubmissionView(
            String id,
            String contestId,
            String contestTitle,
            String title,
            String content,
            String link,
            String ownerUserId,
            String ownerName,
            String teamId,
            String teamName,
            String status,
            String award,
            int averageScore,
            long scoreCount,
            Integer myScore,
            String myComment,
            Integer myContentScore,
            Integer myCreativityScore,
            Integer myExpressionScore,
            LocalDateTime submittedAt,
            LocalDateTime updatedAt
    ) {
    }

    public record LeaderboardEntry(
            int rank,
            String submissionId,
            String title,
            String ownerName,
            String teamName,
            String award,
            int averageScore,
            long scoreCount,
            LocalDateTime submittedAt
    ) {
    }

    public record SubmissionFileView(
            String id,
            String originalName,
            String contentType,
            long size,
            String url,
            LocalDateTime createdAt
    ) {
    }

    // ---------- 竞赛数据看板 ----------

    public record DashboardDeadline(
            String contestId,
            String title,
            LocalDate date,
            String type
    ) {
    }

    public record DashboardCompetitionRow(
            String id,
            String title,
            String status,
            LocalDate contestDate,
            LocalDate registrationDeadline,
            long registered,
            long waitlist,
            long pending,
            Integer capacity,
            int fillPercent
    ) {
    }

    public record DashboardRegistrationRow(
            String contestId,
            String title,
            String category,
            LocalDate contestDate,
            LocalDate registrationDeadline,
            String status
    ) {
    }

    public record DashboardView(
            String role,
            long activeRegistrations,
            long pendingRegistrations,
            long waitlistRegistrations,
            long totalCompetitions,
            long totalContestants,
            long totalSubmissions,
            List<DashboardCompetitionRow> competitions,
            List<DashboardRegistrationRow> registrations,
            List<DashboardDeadline> upcoming
    ) {
    }
}