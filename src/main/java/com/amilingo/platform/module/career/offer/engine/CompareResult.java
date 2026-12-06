package com.amilingo.platform.module.career.offer.engine;

import java.util.List;
import java.util.Map;

/** Output of the deterministic comparison engine. All money is in the offer's own currency unless stated. */
public final class CompareResult {

    private CompareResult() {
    }

    /** One calculation step, shown in the UI so every number can be traced. */
    public record Step(String label, String formula, Double value) {
    }

    /**
     * Income and deductions for one amount view (GUARANTEED / TARGET / MAX) and one period (FIRST_YEAR / LONG_TERM).
     * A null amount means it could not be computed because an input is missing; see {@code missing}.
     */
    public record PeriodResult(
            String basis,
            String period,
            Double grossCash,
            Double fixedCash,
            Double variableCash,
            Double oneTimeCash,
            Double equity,
            Double employeeSocial,
            Double housingFundEmployee,
            Double tax,
            Double netCash,
            Double employerRetirement,
            Double benefitValue,
            Double annualLivingCost,
            Double costAdjustedNet,
            Double fixedShare,
            List<String> taxNotes,
            List<Step> steps,
            List<String> missing
    ) {
    }

    public record Hours(
            Double weeklyHours,
            Double workingWeeks,
            Double annualHours,
            Double commuteHoursAnnual,
            Double effectiveHourly,
            Double commuteAdjustedHourly,
            List<String> assumptions,
            List<String> missing
    ) {
    }

    public record FactorScore(String factor, Double score, Integer weight, Double contribution, String basis, String kind) {
    }

    public record Risk(String level, String code, String message) {
    }

    public record OfferResult(
            String offerId,
            String company,
            String title,
            String region,
            String city,
            String currency,
            Map<String, PeriodResult> periods,
            Hours hours,
            String visaCertainty,
            List<FactorScore> scores,
            Double composite,
            Integer coverage,
            List<Step> compositeSteps,
            List<Risk> risks,
            List<String> missing,
            List<String> ruleCodes,
            List<String> toVerify
    ) {
    }

    public record Comparison(
            String asOf,
            String baseCurrency,
            Map<String, Double> valueInCny,
            String fxAsOf,
            String fxSource,
            boolean fxManual,
            String scoreBasis,
            String scorePeriod,
            boolean includeEquity,
            Map<String, Integer> weights,
            List<OfferResult> offers,
            List<String> ranking,
            String recommendation,
            List<String> notes,
            List<String> ruleCodes
    ) {
    }
}
