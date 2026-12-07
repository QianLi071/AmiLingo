package com.amilingo.platform.module.contest.dto;

import com.amilingo.platform.module.contest.enums.ContestRole;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalDateTime;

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
            @NotBlank(message = "Title is required") String title,
            String category,
            String organizer,
            String location,
            LocalDate contestDate,
            LocalDate registrationDeadline,
            @Min(value = 0, message = "Capacity cannot be negative") Integer capacity,
            String contact,
            String description,
            String article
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
            Integer capacity,
            long registeredCount,
            String contact,
            String description,
            String article,
            String createdBy,
            String createdByName,
            boolean mine,
            boolean registeredByMe,
            boolean full,
            boolean deadlinePassed,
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
            @NotBlank(message = "Title is required") String title,
            String category,
            String organizer,
            String location,
            LocalDate contestDate,
            LocalDate registrationDeadline,
            @Min(value = 0, message = "Capacity cannot be negative") Integer capacity,
            String contact,
            String description,
            String model
    ) {
    }

    public record AiReportView(
            String article
    ) {
    }

    public record AiModelView(
            java.util.List<String> models,
            String defaultModel
    ) {
    }
}