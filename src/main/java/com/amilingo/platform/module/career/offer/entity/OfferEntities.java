package com.amilingo.platform.module.career.offer.entity;

import com.amilingo.platform.common.util.Snowflake;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Lob;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Tables of the Offer Compare module (all prefixed career_offer_). Schema is created by JPA (ddl-auto: update),
 * the same way as every other module; docs/offer-compare-schema.sql documents the resulting DDL.
 * Rows are scoped by an anonymous browser workspace id because the career module has no login.
 */
public final class OfferEntities {

    private OfferEntities() {
    }

    private static final int JSON = 16_777_215;   // MEDIUMTEXT

    @jakarta.persistence.MappedSuperclass
    @Getter @Setter @NoArgsConstructor
    public abstract static class Base {
        @Id
        @Column(name = "id", nullable = false, updatable = false)
        private Long id;
        @Column(name = "created_at", nullable = false, updatable = false)
        private LocalDateTime createdAt;
        @Column(name = "updated_at", nullable = false)
        private LocalDateTime updatedAt;

        @PrePersist
        void prePersist() {
            if (id == null) id = Snowflake.nextId();
            LocalDateTime now = LocalDateTime.now();
            if (createdAt == null) createdAt = now;
            updatedAt = now;
        }

        @PreUpdate
        void preUpdate() {
            updatedAt = LocalDateTime.now();
        }
    }

    /** Offer: company, role, location, contract and verification state. */
    @Entity(name = "CareerOfferOffer") @Getter @Setter @NoArgsConstructor
    @Table(name = "career_offer_offers", indexes = @Index(name = "idx_offer_ws", columnList = "workspace_id"))
    public static class Offer extends Base {
        @Column(name = "workspace_id", nullable = false, length = 64) private String workspaceId;
        @Column(name = "company", nullable = false, length = 128) private String company;
        @Column(name = "title", nullable = false, length = 128) private String title;
        @Column(name = "industry", length = 64) private String industry;
        @Column(name = "region", nullable = false, length = 32) private String region;
        @Column(name = "city", length = 64) private String city;
        @Column(name = "currency", nullable = false, length = 3) private String currency;
        @Column(name = "contract_type", length = 16) private String contractType;
        @Column(name = "source_type", length = 16) private String source;
        @Column(name = "source_ref", length = 200) private String sourceRef;
        @Column(name = "verification_status", length = 16) private String verificationStatus;
        @Column(name = "ai_confidence") private Double aiConfidence;
        @Column(name = "probation_months") private Integer probationMonths;
        @Column(name = "probation_pay_rate") private Double probationPayRate;
        @Column(name = "notice_months") private Integer noticeMonths;
        @Column(name = "non_compete_months") private Integer nonCompeteMonths;
        @Column(name = "non_compete_paid") private Boolean nonCompetePaid;
        @Column(name = "termination_notes", length = 2000) private String terminationNotes;
        @Column(name = "notes", length = 3000) private String notes;
        @Lob @Column(name = "ratings_json", length = JSON) private String ratingsJson;
        @Lob @Column(name = "missing_json", length = JSON) private String missingJson;
    }

    /** Compensation item with guaranteed / target / max amounts and cash, tax and recurrence attributes. */
    @Entity(name = "CareerOfferPayItem") @Getter @Setter @NoArgsConstructor
    @Table(name = "career_offer_pay_items", indexes = @Index(name = "idx_pay_offer", columnList = "offer_id"))
    public static class PayItem extends Base {
        @Column(name = "offer_id", nullable = false) private Long offerId;
        @Column(name = "sort_order") private Integer position;
        @Column(name = "item_kind", nullable = false, length = 32) private String kind;
        @Column(name = "label", length = 120) private String label;
        @Column(name = "item_unit", nullable = false, length = 16) private String unit;
        @Column(name = "guaranteed_amount") private Double guaranteedAmount;
        @Column(name = "target_amount") private Double targetAmount;
        @Column(name = "max_amount") private Double maxAmount;
        @Column(name = "months_per_year") private Double monthsPerYear;
        @Column(name = "is_guaranteed") private Boolean guaranteed;
        @Column(name = "is_recurring") private Boolean recurring;
        @Column(name = "is_taxable") private Boolean taxable;
        @Column(name = "is_cash") private Boolean cash;
        @Column(name = "vesting_years") private Integer vestingYears;
        @Column(name = "status", length = 16) private String status;
        @Column(name = "evidence", length = 1000) private String evidence;
    }

    @Entity(name = "CareerOfferBenefit") @Getter @Setter @NoArgsConstructor
    @Table(name = "career_offer_benefits", indexes = @Index(name = "idx_benefit_offer", columnList = "offer_id"))
    public static class Benefit extends Base {
        @Column(name = "offer_id", nullable = false) private Long offerId;
        @Column(name = "sort_order") private Integer position;
        @Column(name = "benefit_type", nullable = false, length = 32) private String type;
        @Column(name = "label", length = 120) private String label;
        @Column(name = "annual_value") private Double annualValue;
        @Column(name = "status", length = 16) private String status;
        @Column(name = "evidence", length = 1000) private String evidence;
    }

    /** Hours, schedule, overtime, remote work and commute; one row per offer. */
    @Entity(name = "CareerOfferWorkCondition") @Getter @Setter @NoArgsConstructor
    @Table(name = "career_offer_work_conditions", indexes = @Index(name = "idx_work_offer", columnList = "offer_id", unique = true))
    public static class WorkCondition extends Base {
        @Column(name = "offer_id", nullable = false) private Long offerId;
        @Column(name = "weekly_hours") private Double weeklyHours;
        @Column(name = "days_per_week") private Double daysPerWeek;
        @Column(name = "schedule_type", length = 24) private String schedule;
        @Column(name = "overtime_paid") private Boolean overtimePaid;
        @Column(name = "overtime_notes", length = 500) private String overtimeNotes;
        @Column(name = "night_shift") private Boolean nightShift;
        @Column(name = "remote_days_per_week") private Double remoteDaysPerWeek;
        @Column(name = "commute_minutes_one_way") private Integer commuteMinutesOneWay;
        @Column(name = "cross_border") private Boolean crossBorder;
        @Column(name = "annual_leave_days") private Double annualLeaveDays;
    }

    /** Region-specific inputs: city rule set, deductions, allowances, residency and work permit; one row per offer. */
    @Entity(name = "CareerOfferRegionProfile") @Getter @Setter @NoArgsConstructor
    @Table(name = "career_offer_region_profiles", indexes = @Index(name = "idx_region_offer", columnList = "offer_id", unique = true))
    public static class RegionProfile extends Base {
        @Column(name = "offer_id", nullable = false) private Long offerId;
        @Column(name = "rule_city", length = 16) private String ruleCity;
        @Column(name = "custom_base_min") private Double customBaseMin;
        @Column(name = "custom_base_max") private Double customBaseMax;
        @Column(name = "custom_hf_min") private Double customHousingFundMin;
        @Column(name = "custom_hf_max") private Double customHousingFundMax;
        @Column(name = "social_base_override") private Double socialBaseOverride;
        @Column(name = "housing_fund_rate") private Double housingFundRate;
        @Column(name = "special_deductions_annual") private Double specialDeductionsAnnual;
        @Column(name = "hk_allowances") private Double hkAllowances;
        @Column(name = "hk_other_deductions") private Double hkOtherDeductions;
        @Column(name = "residency", length = 16) private String residency;
        @Column(name = "work_permit_type", length = 16) private String workPermitType;
        @Column(name = "work_permit_status", length = 24) private String workPermitStatus;
        @Column(name = "employer_quota_confirmed") private Boolean employerQuotaConfirmed;
        @Column(name = "permit_notes", length = 1000) private String permitNotes;
    }

    /** Living-cost scenario: monthly costs per offer and the base currency. */
    @Entity(name = "CareerOfferScenario") @Getter @Setter @NoArgsConstructor
    @Table(name = "career_offer_scenarios", indexes = @Index(name = "idx_scenario_ws", columnList = "workspace_id"))
    public static class Scenario extends Base {
        @Column(name = "workspace_id", nullable = false, length = 64) private String workspaceId;
        @Column(name = "name", nullable = false, length = 80) private String name;
        @Column(name = "base_currency", length = 3) private String baseCurrency;
        @Lob @Column(name = "costs_json", length = JSON) private String costsJson;
    }

    @Entity(name = "CareerOfferWeightProfile") @Getter @Setter @NoArgsConstructor
    @Table(name = "career_offer_weight_profiles", indexes = @Index(name = "idx_weight_ws", columnList = "workspace_id"))
    public static class WeightProfile extends Base {
        @Column(name = "workspace_id", nullable = false, length = 64) private String workspaceId;
        @Column(name = "name", nullable = false, length = 80) private String name;
        @Lob @Column(name = "weights_json", length = JSON) private String weightsJson;
    }

    /** A saved comparison: the inputs, rule versions and exchange rates it used, and the frozen result. */
    @Entity(name = "CareerOfferComparison") @Getter @Setter @NoArgsConstructor
    @Table(name = "career_offer_comparisons", indexes = @Index(name = "idx_comparison_ws", columnList = "workspace_id"))
    public static class Comparison extends Base {
        @Column(name = "workspace_id", nullable = false, length = 64) private String workspaceId;
        @Column(name = "title", length = 200) private String title;
        @Column(name = "as_of", nullable = false) private LocalDate asOf;
        @Column(name = "fx_snapshot_id") private Long fxSnapshotId;
        @Column(name = "scenario_id") private Long scenarioId;
        @Column(name = "weight_profile_id") private Long weightProfileId;
        @Column(name = "rule_codes", length = 1000) private String ruleCodes;
        @Lob @Column(name = "input_json", length = JSON) private String inputJson;
        @Lob @Column(name = "result_json", length = JSON) private String resultJson;
        @Lob @Column(name = "advice_json", length = JSON) private String adviceJson;
    }

    /** Versioned tax / contribution rule set. Published versions are never edited in place. */
    @Entity(name = "CareerOfferRuleVersion") @Getter @Setter @NoArgsConstructor
    @Table(name = "career_offer_rule_versions", indexes = @Index(name = "idx_rule_code", columnList = "code", unique = true))
    public static class RuleVersion extends Base {
        @Column(name = "code", nullable = false, length = 64) private String code;
        @Column(name = "name", length = 200) private String name;
        @Column(name = "region", nullable = false, length = 32) private String region;
        @Column(name = "item_kind", nullable = false, length = 32) private String kind;
        @Column(name = "city", length = 32) private String city;
        @Column(name = "effective_from", nullable = false) private LocalDate effectiveFrom;
        @Column(name = "effective_to") private LocalDate effectiveTo;
        @Lob @Column(name = "params_json", length = JSON) private String paramsJson;
        @Lob @Column(name = "to_verify_json", length = JSON) private String toVerifyJson;
    }

    @Entity(name = "CareerOfferRuleSource") @Getter @Setter @NoArgsConstructor
    @Table(name = "career_offer_rule_sources", indexes = @Index(name = "idx_source_rule", columnList = "rule_code"))
    public static class RuleSource extends Base {
        @Column(name = "rule_code", nullable = false, length = 64) private String ruleCode;
        @Column(name = "title", nullable = false, length = 400) private String title;
        @Column(name = "publisher", length = 200) private String publisher;
        @Column(name = "url", nullable = false, length = 1000) private String url;
        @Column(name = "published", length = 32) private String published;
    }

    /** Exchange-rate snapshot. Defaults have no workspace; user-entered rates are marked manual. */
    @Entity(name = "CareerOfferFxSnapshot") @Getter @Setter @NoArgsConstructor
    @Table(name = "career_offer_fx_snapshots", indexes = @Index(name = "idx_fx_ws", columnList = "workspace_id"))
    public static class FxSnapshot extends Base {
        @Column(name = "workspace_id", length = 64) private String workspaceId;
        @Column(name = "code", length = 64) private String code;
        @Column(name = "as_of", nullable = false) private LocalDate asOf;
        @Lob @Column(name = "rates_json", length = JSON) private String ratesJson;
        @Column(name = "source", length = 500) private String source;
        @Column(name = "is_manual", nullable = false) private boolean manual;
    }

    /** Uploaded file metadata and parsed text. The original file bytes are not stored. */
    @Entity(name = "CareerOfferSourceFile") @Getter @Setter @NoArgsConstructor
    @Table(name = "career_offer_source_files", indexes = @Index(name = "idx_file_ws", columnList = "workspace_id"))
    public static class SourceFile extends Base {
        @Column(name = "workspace_id", nullable = false, length = 64) private String workspaceId;
        @Column(name = "file_name", length = 255) private String fileName;
        @Column(name = "mime_type", length = 100) private String mimeType;
        @Column(name = "kind", length = 16) private String kind;
        @Column(name = "size_bytes") private Long sizeBytes;
        @Column(name = "sha256", length = 64) private String sha256;
        @Lob @Column(name = "text_excerpt", length = JSON) private String textExcerpt;
    }

    /** One AI extraction run: what was read, confidence per field, and whether the user applied it. */
    @Entity(name = "CareerOfferAiExtraction") @Getter @Setter @NoArgsConstructor
    @Table(name = "career_offer_ai_extractions", indexes = @Index(name = "idx_extraction_ws", columnList = "workspace_id"))
    public static class AiExtraction extends Base {
        @Column(name = "workspace_id", nullable = false, length = 64) private String workspaceId;
        @Column(name = "source_file_id") private Long sourceFileId;
        @Column(name = "model", length = 64) private String model;
        @Column(name = "status", nullable = false, length = 16) private String status;
        @Column(name = "overall_confidence") private Double overallConfidence;
        @Lob @Column(name = "result_json", length = JSON) private String resultJson;
        @Column(name = "applied_offer_id") private Long appliedOfferId;
    }
}
