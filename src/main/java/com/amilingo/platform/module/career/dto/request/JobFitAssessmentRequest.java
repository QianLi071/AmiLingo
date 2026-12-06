package com.amilingo.platform.module.career.dto.request;

import com.amilingo.platform.module.career.enums.JobRegion;
import com.amilingo.platform.module.career.enums.JobType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record JobFitAssessmentRequest(
        @NotBlank(message = "Major is required.") @Size(max = 128, message = "Major must be at most 128 characters.") String major,
        @Size(max = 30, message = "Skills can contain at most 30 items.") List<@NotBlank(message = "Each skill must not be empty.") @Size(max = 64, message = "Each skill must be at most 64 characters.") String> skills,
        @Size(max = 2000, message = "Experience summary must be at most 2000 characters.") String experienceSummary,
        JobRegion preferredRegion,
        JobType preferredJobType,
        @Size(max = 10000, message = "Full job description must be at most 10000 characters.") String fullJobDescription
) {
}
