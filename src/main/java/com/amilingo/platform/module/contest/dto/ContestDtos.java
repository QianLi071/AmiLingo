package com.amilingo.platform.module.contest.dto;

import com.amilingo.platform.module.contest.enums.ContestRole;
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
}