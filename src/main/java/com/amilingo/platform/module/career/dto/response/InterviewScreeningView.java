package com.amilingo.platform.module.career.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/** Result of the interview-screening skill. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record InterviewScreeningView(
        String verdict,
        String headline,
        String summary,
        List<Signal> signals,
        List<String> unknowns,
        List<String> hrQuestions,
        List<String> safetyTips,
        String companyName,
        String disclaimer
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Signal(
            String id,
            String category,
            String severity,
            String evidence,
            String explanation
    ) {
    }
}
