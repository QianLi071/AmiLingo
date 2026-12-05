package com.amilingo.platform.module.career.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * One turn of an AI mock interview. The browser keeps the transcript and plan and sends them back on
 * every turn; the server stores nothing.
 */
public record MockInterviewTurnRequest(
        @NotBlank(message = "Action is required.")
        @Pattern(regexp = "START|ANSWER|STOP", message = "Action must be START, ANSWER or STOP.") String action,

        @NotBlank(message = "Job title is required.") @Size(max = 128, message = "Job title must be at most 128 characters.") String jobTitle,
        @Pattern(regexp = "INTERN|JUNIOR|MID|SENIOR|LEAD|EXECUTIVE", message = "Level is invalid.") String level,
        @Pattern(regexp = "HR|BEHAVIORAL|TECHNICAL|FINAL|MIXED", message = "Interview type is invalid.") String interviewType,
        @Pattern(regexp = "15|30|45", message = "Duration must be 15, 30 or 45 minutes.") String durationMinutes,
        @Pattern(regexp = "FRIENDLY|NEUTRAL|TOUGH", message = "Interviewer style is invalid.") String style,
        @Size(max = 128, message = "Company must be at most 128 characters.") String company,
        @Pattern(regexp = "\\d{1,19}", message = "Job ID is invalid.") String targetJobId,
        @Size(max = 10000, message = "Job posting must be at most 10000 characters.") String jobPosting,
        @Size(max = 12000, message = "CV must be at most 12000 characters.") String cv,

        @Valid Plan plan,
        @Size(max = 80, message = "The interview is too long.") List<@Valid Message> messages
) {

    public record Plan(
            @Size(max = 200, message = "Plan format is too long.") String format,
            Integer totalQuestions,
            @Size(max = 8, message = "Too many competencies.") List<@Valid Competency> competencies
    ) {
    }

    public record Competency(
            @Size(max = 120, message = "Competency name is too long.") String name,
            Integer weight
    ) {
    }

    public record Message(
            @NotBlank(message = "Message role is required.")
            @Pattern(regexp = "INTERVIEWER|CANDIDATE", message = "Message role is invalid.") String role,
            @Size(max = 4000, message = "Each message must be at most 4000 characters.") String content,
            Integer questionNumber,
            Boolean followUp
    ) {
    }
}
