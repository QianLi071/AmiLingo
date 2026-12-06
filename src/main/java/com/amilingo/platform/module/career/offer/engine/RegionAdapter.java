package com.amilingo.platform.module.career.offer.engine;

import com.amilingo.platform.module.career.offer.dto.OfferDtos.OfferDto;
import com.amilingo.platform.module.career.offer.engine.CompareResult.Step;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Region-specific taxes and contributions. The comparison engine is shared; only these rules differ by region. */
public interface RegionAdapter {

    String region();

    TaxOutcome apply(IncomeParts income, OfferDto offer, RuleBook rules, LocalDate date);

    /** Annual amounts in the offer currency. Null tax means it could not be estimated (see missing). */
    final class TaxOutcome {
        public Double employeeSocial = 0.0;
        public Double housingFundEmployee = 0.0;
        public Double tax;
        /** Employer pension / social security, shown for information. */
        public double employerRetirement;
        /** Employer money the employee can eventually withdraw (housing fund, MPF), counted as benefit value. */
        public double employerCashLikeBenefit;
        public final List<String> notes = new ArrayList<>();
        public final List<Step> steps = new ArrayList<>();
        public final List<String> missing = new ArrayList<>();
        public final Set<String> ruleCodes = new LinkedHashSet<>();
        public final Set<String> toVerify = new LinkedHashSet<>();

        void use(RuleBook.RuleVersion rule) {
            ruleCodes.add(rule.code());
            rule.toVerify().forEach(field -> toVerify.add(rule.code() + ": " + field));
        }
    }

    /** Progressive tax on a cumulative table of [upper bound, rate, quick deduction]. */
    static double quickDeductionTax(double taxable, tools.jackson.databind.JsonNode brackets) {
        if (taxable <= 0) return 0;
        for (var b : brackets) {
            boolean last = b.get(0).isNull();
            if (last || taxable <= b.get(0).asDouble()) {
                return taxable * b.get(1).asDouble() - b.get(2).asDouble();
            }
        }
        throw new IllegalStateException("Bracket table has no open upper band");
    }

    static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
