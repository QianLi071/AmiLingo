package com.amilingo.platform.module.career.offer.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

/**
 * Unified Offer data model shared by the API, the database mapping and the comparison engine.
 * Every numeric field is nullable: null means "to confirm" and is never treated as 0.
 */
public final class OfferDtos {

    private OfferDtos() {
    }

    public static final String REGIONS = "MAINLAND_CHINA|HONG_KONG|MACAO";
    public static final String CURRENCIES = "CNY|HKD|MOP";

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record OfferDto(
            String id,
            @NotBlank(message = "Company is required.") @Size(max = 128, message = "Company must be at most 128 characters.") String company,
            @NotBlank(message = "Job title is required.") @Size(max = 128, message = "Job title must be at most 128 characters.") String title,
            @Size(max = 64, message = "Industry must be at most 64 characters.") String industry,
            @NotBlank(message = "Region is required.") @Pattern(regexp = REGIONS, message = "Region must be MAINLAND_CHINA, HONG_KONG or MACAO.") String region,
            @Size(max = 64, message = "City must be at most 64 characters.") String city,
            @NotBlank(message = "Currency is required.") @Pattern(regexp = CURRENCIES, message = "Currency must be CNY, HKD or MOP.") String currency,
            @Pattern(regexp = "PERMANENT|FIXED_TERM|INTERNSHIP|PART_TIME|UNKNOWN", message = "Contract type is invalid.") String contractType,
            @Pattern(regexp = "MANUAL|JOB|AI|SAMPLE|LOCAL", message = "Source is invalid.") String source,
            @Size(max = 200, message = "Source reference must be at most 200 characters.") String sourceRef,
            @Pattern(regexp = "UNVERIFIED|VERIFIED", message = "Verification status is invalid.") String verificationStatus,
            @DecimalMin(value = "0", message = "Confidence must be between 0 and 1.") @DecimalMax(value = "1", message = "Confidence must be between 0 and 1.") Double aiConfidence,
            @Min(value = 0, message = "Probation months cannot be negative.") @Max(value = 24, message = "Probation months look too long.") Integer probationMonths,
            @DecimalMin(value = "0", message = "Probation pay rate must be between 0 and 1.") @DecimalMax(value = "1", message = "Probation pay rate must be between 0 and 1.") Double probationPayRate,
            @Min(value = 0, message = "Notice months cannot be negative.") Integer noticeMonths,
            @Min(value = 0, message = "Non-compete months cannot be negative.") Integer nonCompeteMonths,
            Boolean nonCompetePaid,
            @Size(max = 2000, message = "Termination notes must be at most 2000 characters.") String terminationNotes,
            @Size(max = 3000, message = "Notes must be at most 3000 characters.") String notes,
            Map<String, Integer> ratings,
            @Size(max = 30, message = "Too many pay items.") List<@Valid PayItemDto> payItems,
            @Size(max = 30, message = "Too many benefits.") List<@Valid BenefitDto> benefits,
            @Valid WorkConditionDto work,
            @Valid RegionProfileDto regionProfile,
            List<String> missingFields
    ) {
    }

    /** One compensation item. guaranteed / target / max are the three amount views; any may be null. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PayItemDto(
            String id,
            @NotBlank(message = "Pay item kind is required.")
            @Pattern(regexp = "BASE|GUARANTEED_BONUS|PERFORMANCE_BONUS|COMMISSION|ALLOWANCE|HOUSING|MEAL|SERVICE_CHARGE|TIPS|SIGN_ON|RELOCATION|EQUITY|OTHER",
                    message = "Pay item kind is invalid.") String kind,
            @Size(max = 120, message = "Pay item label must be at most 120 characters.") String label,
            @NotBlank(message = "Pay item unit is required.")
            @Pattern(regexp = "MONTHLY|ANNUAL|HOURLY|ONE_TIME|MONTHS_OF_BASE", message = "Pay item unit is invalid.") String unit,
            @DecimalMin(value = "0", message = "Amounts cannot be negative.") Double guaranteedAmount,
            @DecimalMin(value = "0", message = "Amounts cannot be negative.") Double targetAmount,
            @DecimalMin(value = "0", message = "Amounts cannot be negative.") Double maxAmount,
            @DecimalMin(value = "1", message = "Months per year must be at least 1.") @DecimalMax(value = "24", message = "Months per year looks too high.") Double monthsPerYear,
            Boolean guaranteed,
            Boolean recurring,
            Boolean taxable,
            Boolean cash,
            @Min(value = 1, message = "Vesting years must be at least 1.") @Max(value = 10, message = "Vesting years looks too long.") Integer vestingYears,
            @Pattern(regexp = "CONFIRMED|TO_CONFIRM|AI_EXTRACTED", message = "Status is invalid.") String status,
            @Size(max = 1000, message = "Evidence must be at most 1000 characters.") String evidence
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record BenefitDto(
            String id,
            @NotBlank(message = "Benefit type is required.")
            @Pattern(regexp = "MEDICAL|HOUSING|MEALS|ACCOMMODATION|TRANSPORT|RETIREMENT_EXTRA|TRAINING|OTHER", message = "Benefit type is invalid.") String type,
            @Size(max = 120, message = "Benefit label must be at most 120 characters.") String label,
            @DecimalMin(value = "0", message = "Benefit value cannot be negative.") Double annualValue,
            @Pattern(regexp = "CONFIRMED|TO_CONFIRM|AI_EXTRACTED", message = "Status is invalid.") String status,
            @Size(max = 1000, message = "Evidence must be at most 1000 characters.") String evidence
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record WorkConditionDto(
            @DecimalMin(value = "1", message = "Weekly hours must be at least 1.") @DecimalMax(value = "100", message = "Weekly hours looks too high.") Double weeklyHours,
            @DecimalMin(value = "1", message = "Days per week must be at least 1.") @DecimalMax(value = "7", message = "Days per week cannot exceed 7.") Double daysPerWeek,
            @Pattern(regexp = "STANDARD|NINE_NINE_SIX|BIG_SMALL_WEEK|SHIFT|FLEXIBLE", message = "Schedule is invalid.") String schedule,
            Boolean overtimePaid,
            @Size(max = 500, message = "Overtime notes must be at most 500 characters.") String overtimeNotes,
            Boolean nightShift,
            @DecimalMin(value = "0", message = "Remote days cannot be negative.") @DecimalMax(value = "7", message = "Remote days cannot exceed 7.") Double remoteDaysPerWeek,
            @Min(value = 0, message = "Commute cannot be negative.") @Max(value = 300, message = "Commute looks too long.") Integer commuteMinutesOneWay,
            Boolean crossBorder,
            @DecimalMin(value = "0", message = "Annual leave cannot be negative.") @DecimalMax(value = "60", message = "Annual leave looks too high.") Double annualLeaveDays
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RegionProfileDto(
            @Pattern(regexp = "SHANGHAI|BEIJING|CUSTOM", message = "Rule city must be SHANGHAI, BEIJING or CUSTOM.") String ruleCity,
            @DecimalMin(value = "0", message = "Base cannot be negative.") Double customBaseMin,
            @DecimalMin(value = "0", message = "Base cannot be negative.") Double customBaseMax,
            @DecimalMin(value = "0", message = "Base cannot be negative.") Double customHousingFundMin,
            @DecimalMin(value = "0", message = "Base cannot be negative.") Double customHousingFundMax,
            @DecimalMin(value = "0", message = "Base cannot be negative.") Double socialBaseOverride,
            @DecimalMin(value = "0", message = "Housing fund rate must be between 0 and 0.12.") @DecimalMax(value = "0.12", message = "Housing fund rate must be between 0 and 0.12.") Double housingFundRate,
            @DecimalMin(value = "0", message = "Deductions cannot be negative.") Double specialDeductionsAnnual,
            @DecimalMin(value = "0", message = "Allowances cannot be negative.") Double hkAllowances,
            @DecimalMin(value = "0", message = "Deductions cannot be negative.") Double hkOtherDeductions,
            @Pattern(regexp = "RESIDENT|NON_RESIDENT", message = "Residency must be RESIDENT or NON_RESIDENT.") String residency,
            @Pattern(regexp = "NONE|IANG|ASMTP|TTPS|GEP|QMAS|BLUE_CARD|OTHER", message = "Work permit type is invalid.") String workPermitType,
            @Pattern(regexp = "NOT_REQUIRED|HELD|APPROVED|EMPLOYER_SPONSORING|APPLICATION_PENDING|NOT_STARTED|UNKNOWN", message = "Work permit status is invalid.") String workPermitStatus,
            Boolean employerQuotaConfirmed,
            @Size(max = 1000, message = "Permit notes must be at most 1000 characters.") String permitNotes
    ) {
    }

    /** Monthly living costs for one offer, in that offer's currency. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CostDto(
            @Pattern(regexp = "LOCAL|CROSS_BORDER", message = "Housing mode must be LOCAL or CROSS_BORDER.") String housingMode,
            @DecimalMin(value = "0", message = "Costs cannot be negative.") Double rent,
            @DecimalMin(value = "0", message = "Costs cannot be negative.") Double transport,
            @DecimalMin(value = "0", message = "Costs cannot be negative.") Double food,
            @DecimalMin(value = "0", message = "Costs cannot be negative.") Double medical,
            @DecimalMin(value = "0", message = "Costs cannot be negative.") Double other
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ScenarioDto(
            String id,
            @NotBlank(message = "Scenario name is required.") @Size(max = 80, message = "Scenario name must be at most 80 characters.") String name,
            @Pattern(regexp = CURRENCIES, message = "Base currency must be CNY, HKD or MOP.") String baseCurrency,
            Map<String, @Valid CostDto> costs
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record WeightProfileDto(
            String id,
            @NotBlank(message = "Profile name is required.") @Size(max = 80, message = "Profile name must be at most 80 characters.") String name,
            Map<String, Integer> weights
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record FxSnapshotDto(
            String id,
            String asOf,
            Map<String, Double> valueInCny,
            @Size(max = 500, message = "Source must be at most 500 characters.") String source,
            Boolean manual
    ) {
    }
}
