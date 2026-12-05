package com.amilingo.platform.module.career.offer.engine;

import com.amilingo.platform.module.career.offer.dto.OfferDtos.OfferDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.RegionProfileDto;
import com.amilingo.platform.module.career.offer.engine.CompareResult.Step;

import java.time.LocalDate;
import java.util.Optional;

import static com.amilingo.platform.module.career.offer.engine.IncomeParts.fmt;
import static com.amilingo.platform.module.career.offer.engine.IncomeParts.pct;

/**
 * Mainland China: city-specific social insurance and housing fund (never a national figure),
 * annual comprehensive income tax, and the annual one-off bonus option where it is still in force.
 */
public class MainlandAdapter implements RegionAdapter {

    @Override
    public String region() {
        return "MAINLAND_CHINA";
    }

    @Override
    public TaxOutcome apply(IncomeParts in, OfferDto offer, RuleBook rules, LocalDate date) {
        TaxOutcome out = new TaxOutcome();
        RegionProfileDto profile = offer.regionProfile();
        String city = profile != null && profile.ruleCity() != null ? profile.ruleCity() : cityFrom(offer.city());

        double baseMin, baseMax, hfMin, hfMax, employeeRate, employeeFixed, employerRate, hfRate;
        if ("CUSTOM".equals(city) || city == null) {
            if (profile == null || profile.customBaseMin() == null || profile.customBaseMax() == null) {
                out.missing.add("Social insurance base limits for " + (offer.city() == null ? "this city" : offer.city())
                        + " (choose Shanghai or Beijing, or enter the city's base limits)");
                out.employeeSocial = null;
                out.housingFundEmployee = null;
                return out;
            }
            baseMin = profile.customBaseMin();
            baseMax = profile.customBaseMax();
            hfMin = profile.customHousingFundMin() == null ? baseMin : profile.customHousingFundMin();
            hfMax = profile.customHousingFundMax() == null ? baseMax : profile.customHousingFundMax();
            employeeRate = 0.105;
            employeeFixed = 0;
            employerRate = 0;
            hfRate = profile.housingFundRate() == null ? 0.05 : profile.housingFundRate();
            out.notes.add("Custom city: employee rates assumed at pension 8% + medical 2% + unemployment 0.5%; employer costs not estimated.");
            out.toVerify.add("Custom city social insurance rates");
        } else {
            Optional<RuleBook.RuleVersion> si = rules.find(region(), "SOCIAL_INSURANCE", city, date);
            if (si.isEmpty()) {
                out.missing.add("No " + city + " social insurance rules in force on " + date);
                out.employeeSocial = null;
                out.housingFundEmployee = null;
                return out;
            }
            RuleBook.RuleVersion r = si.get();
            out.use(r);
            baseMin = r.num("baseMin");
            baseMax = r.num("baseMax");
            hfMin = r.num("housingFundMin");
            hfMax = r.num("housingFundMax");
            employeeRate = sum(r.params().path("employee"));
            employeeFixed = r.numOr("employeeFixedMonthly", 0);
            employerRate = sum(r.params().path("employer"));
            double defaultRate = r.num("housingFundRateDefault");
            hfRate = profile != null && profile.housingFundRate() != null
                    ? RegionAdapter.clamp(profile.housingFundRate(), r.num("housingFundRateMin"), r.num("housingFundRateMax"))
                    : defaultRate;
        }

        if (in.monthlyBase == null) {
            out.employeeSocial = null;
            out.housingFundEmployee = null;
            return out;
        }
        double declared = profile != null && profile.socialBaseOverride() != null ? profile.socialBaseOverride() : in.monthlyBase;
        double base = RegionAdapter.clamp(declared, baseMin, baseMax);
        double hfBase = RegionAdapter.clamp(declared, hfMin, hfMax);
        double socialMonthly = base * employeeRate + employeeFixed;
        double hfMonthly = hfBase * hfRate;
        out.employeeSocial = socialMonthly * 12;
        out.housingFundEmployee = hfMonthly * 12;
        out.employerRetirement = base * employerRate * 12;
        out.employerCashLikeBenefit = hfMonthly * 12;   // employer matches the housing fund; it is withdrawable for housing
        out.steps.add(new Step("Social insurance base", "clamp(" + fmt(declared) + ", " + fmt(baseMin) + ", " + fmt(baseMax) + ")", base));
        out.steps.add(new Step("Employee social insurance", fmt(base) + " x " + pct(employeeRate)
                + (employeeFixed > 0 ? " + " + fmt(employeeFixed) : "") + " x 12", out.employeeSocial));
        out.steps.add(new Step("Employee housing fund", "clamp(" + fmt(declared) + ", " + fmt(hfMin) + ", " + fmt(hfMax) + ") x " + pct(hfRate) + " x 12", out.housingFundEmployee));
        if (profile == null || profile.socialBaseOverride() == null) {
            out.notes.add("Social insurance base assumed equal to monthly base salary; employers often use last year's average wage.");
        }

        Optional<RuleBook.RuleVersion> iitRule = rules.find(region(), "INCOME_TAX", null, date);
        if (iitRule.isEmpty()) {
            out.missing.add("No Mainland income tax rules in force on " + date);
            return out;
        }
        RuleBook.RuleVersion iit = iitRule.get();
        out.use(iit);
        double special = profile != null && profile.specialDeductionsAnnual() != null ? profile.specialDeductionsAnnual() : 0;
        if (profile == null || profile.specialDeductionsAnnual() == null) {
            out.notes.add("No special additional deductions entered (children, housing loan or rent, elderly care…); add yours to refine the estimate.");
        }
        double deductions = iit.num("basicDeductionAnnual") + out.employeeSocial + out.housingFundEmployee + special;
        double comprehensive = in.wages + in.oneTimeTaxable;
        double combinedTax = RegionAdapter.quickDeductionTax(comprehensive + in.bonus - deductions, iit.params().path("annualBrackets"));
        out.steps.add(new Step("Deductions", "60,000 basic + social + housing fund + " + fmt(special) + " special", deductions));
        out.steps.add(new Step("Tax with bonus combined", "annual table on " + fmt(Math.max(0, comprehensive + in.bonus - deductions)), combinedTax));

        boolean separateAllowed = in.bonus > 0 && !date.isAfter(LocalDate.parse(iit.params().path("bonusSeparateTaxationUntil").asString()));
        double tax = combinedTax;
        if (separateAllowed) {
            double salaryTax = RegionAdapter.quickDeductionTax(comprehensive - deductions, iit.params().path("annualBrackets"));
            double bonusTax = bonusTax(in.bonus, iit.params().path("monthlyBrackets"));
            double separate = salaryTax + bonusTax;
            out.steps.add(new Step("Tax with bonus taxed separately", fmt(salaryTax) + " salary + " + fmt(bonusTax) + " bonus (bonus / 12 sets the rate)", separate));
            if (separate < combinedTax) {
                tax = separate;
                out.notes.add("Bonus taxed separately (allowed until " + iit.params().path("bonusSeparateTaxationUntil").asString() + "), which is lower here.");
            } else {
                out.notes.add("Bonus combined with salary, which is lower here than separate taxation.");
            }
        }
        out.tax = Math.max(0, tax);
        return out;
    }

    static double bonusTax(double bonus, tools.jackson.databind.JsonNode monthlyBrackets) {
        double monthly = bonus / 12;
        for (var b : monthlyBrackets) {
            if (b.get(0).isNull() || monthly <= b.get(0).asDouble()) {
                return Math.max(0, bonus * b.get(1).asDouble() - b.get(2).asDouble());
            }
        }
        throw new IllegalStateException("Monthly bracket table has no open band");
    }

    private static double sum(tools.jackson.databind.JsonNode rates) {
        double total = 0;
        for (var entry : rates.properties()) {
            total += entry.getValue().asDouble();
        }
        return total;
    }

    static String cityFrom(String city) {
        if (city == null) return null;
        String c = city.trim().toLowerCase();
        if (c.contains("shanghai") || c.contains("上海")) return "SHANGHAI";
        if (c.contains("beijing") || c.contains("北京")) return "BEIJING";
        return "CUSTOM";
    }
}
