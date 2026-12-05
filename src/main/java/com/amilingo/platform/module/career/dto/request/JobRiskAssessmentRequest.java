package com.amilingo.platform.module.career.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record JobRiskAssessmentRequest(
        @NotBlank(message = "Company name is required.") @Size(max = 128, message = "Company name must be at most 128 characters.") String companyName,
        @PastOrPresent(message = "Registration date cannot be in the future.") LocalDate registrationDate,
        @DecimalMin(value = "0.0", message = "Registered capital cannot be negative.") BigDecimal registeredCapitalAmount,
        @Size(max = 16, message = "Currency must be at most 16 characters.") String registeredCapitalCurrency,
        @Min(value = 0, message = "Employee count cannot be negative.") Integer employeeCount,
        Boolean verifiedBusinessAddress,
        Boolean officialWebsite,
        Boolean salaryUnusuallyHigh,
        Boolean chargesApplicantFees,
        Boolean requestsSensitiveDataBeforeOffer,
        Boolean usesOnlyPersonalMessaging,
        Boolean jobDescriptionClear,
        Boolean providesWrittenTerms
) {
}
