package com.amilingo.platform.module.career.dto.request;

import com.amilingo.platform.module.career.enums.JobRegion;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Interview screening input. Every field except the company name is optional;
 * unknown values are treated as "not checked yet", never as a warning sign.
 */
public record InterviewScreeningRequest(
        @Size(max = 128, message = "Company name must be at most 128 characters.") String companyName,
        @Pattern(regexp = "\\d{1,19}", message = "Job ID is invalid.") String targetJobId,
        JobRegion region,

        // A. Company profile
        @Min(value = 0, message = "Headcount cannot be negative.") Integer headcount,
        @Size(max = 300, message = "Address must be at most 300 characters.") String address,
        Boolean residentialAddress,
        Boolean logoBlackAndWhite,
        Boolean hasCompanyDescription,

        // B. Registry and social insurance (amounts in CNY)
        @DecimalMin(value = "0", message = "Registered capital cannot be negative.") BigDecimal registeredCapitalCny,
        @DecimalMin(value = "0", message = "Paid-in capital cannot be negative.") BigDecimal paidInCapitalCny,
        @Min(value = 0, message = "Insured employees cannot be negative.") Integer insuredEmployees,
        @PastOrPresent(message = "Founded date cannot be in the future.") LocalDate foundedDate,
        @Min(value = 0, message = "Lawsuit count cannot be negative.") Integer lawsuitCount,
        Boolean businessAbnormality,
        Boolean frequentOwnershipChanges,

        // C. Job posting
        @Size(max = 128, message = "Job title must be at most 128 characters.") String jobTitle,
        @Size(max = 64, message = "Salary must be at most 64 characters.") String salary,
        @Size(max = 10000, message = "Job description must be at most 10000 characters.") String jobDescription,

        // D–F. Photos, reviews, HR messages, online reputation
        @Size(max = 2000, message = "Company photos must be at most 2000 characters.") String companyPhotos,
        @Size(max = 3000, message = "HR reviews must be at most 3000 characters.") String hrReviews,
        @Size(max = 6000, message = "HR messages must be at most 6000 characters.") String hrMessages,
        @Size(max = 6000, message = "Online reviews must be at most 6000 characters.") String onlineReviews,
        @Size(max = 3000, message = "Other notes must be at most 3000 characters.") String otherNotes
) {
}
