package com.amilingo.platform.module.career.offer.engine;

import com.amilingo.platform.module.career.offer.dto.OfferDtos.OfferDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.RegionProfileDto;
import com.amilingo.platform.module.career.offer.engine.CompareResult.Step;

import java.time.LocalDate;
import java.util.Optional;

import static com.amilingo.platform.module.career.offer.engine.IncomeParts.fmt;

/**
 * Hong Kong: MPF mandatory contributions and salaries tax, computed both on progressive rates
 * (after the allowances the user actually claims) and at the standard rate; the lower one applies.
 */
public class HongKongAdapter implements RegionAdapter {

    @Override
    public String region() {
        return "HONG_KONG";
    }

    @Override
    public TaxOutcome apply(IncomeParts in, OfferDto offer, RuleBook rules, LocalDate date) {
        TaxOutcome out = new TaxOutcome();
        out.housingFundEmployee = 0.0;
        Optional<RuleBook.RuleVersion> mpfRule = rules.find(region(), "SOCIAL_INSURANCE", null, date);
        Optional<RuleBook.RuleVersion> taxRule = rules.find(region(), "INCOME_TAX", null, date);
        if (mpfRule.isEmpty() || taxRule.isEmpty()) {
            out.missing.add("No Hong Kong MPF or salaries tax rules in force on " + date);
            out.employeeSocial = null;
            return out;
        }
        if (in.monthlyBase == null) {
            out.employeeSocial = null;
            return out;
        }
        RuleBook.RuleVersion mpf = mpfRule.get();
        RuleBook.RuleVersion st = taxRule.get();
        out.use(mpf);
        out.use(st);

        double monthlyRelevant = in.wages / 12;
        double[] contributions = mpf(monthlyRelevant, in.bonus + in.oneTimeTaxable, mpf);
        out.employeeSocial = contributions[0];
        out.employerCashLikeBenefit = contributions[1];
        out.steps.add(new Step("Employee MPF", "5% of monthly relevant income " + fmt(monthlyRelevant)
                + " (none below " + fmt(mpf.num("minRelevantIncome")) + ", capped at " + fmt(mpf.num("monthlyCap")) + "/month), bonus month included", out.employeeSocial));
        out.steps.add(new Step("Employer MPF", "5% of relevant income, capped at " + fmt(mpf.num("monthlyCap")) + "/month", out.employerCashLikeBenefit));

        RegionProfileDto profile = offer.regionProfile();
        double assessable = in.taxableCash();
        double mpfDeduction = Math.min(out.employeeSocial, st.num("mpfDeductionCap"));
        double otherDeductions = profile != null && profile.hkOtherDeductions() != null ? profile.hkOtherDeductions() : 0;
        double netIncome = Math.max(0, assessable - mpfDeduction - otherDeductions);
        double allowances = profile != null && profile.hkAllowances() != null ? profile.hkAllowances() : st.num("basicAllowance");
        if (profile == null || profile.hkAllowances() == null) {
            out.notes.add("Only the basic allowance (" + fmt(st.num("basicAllowance")) + ") is applied; enter your total allowances (married, child, dependent parent…) to refine.");
        }
        double netChargeable = Math.max(0, netIncome - allowances);
        double progressive = progressive(netChargeable, st);
        double threshold = st.num("standardRateThreshold");
        double standard = Math.min(netIncome, threshold) * st.num("standardRateFirst")
                + Math.max(0, netIncome - threshold) * st.num("standardRateRemainder");
        out.steps.add(new Step("Net income", fmt(assessable) + " assessable − " + fmt(mpfDeduction) + " MPF − " + fmt(otherDeductions) + " other deductions", netIncome));
        out.steps.add(new Step("Progressive tax", "bands on net chargeable income " + fmt(netIncome) + " − " + fmt(allowances) + " allowances", progressive));
        out.steps.add(new Step("Standard rate tax", "15% on the first " + fmt(threshold) + ", 16% above", standard));
        double tax = Math.min(progressive, standard);
        out.notes.add((progressive <= standard ? "Progressive rates" : "Standard rate") + " apply because they give the lower tax.");

        double reductionRate = st.numOr("oneOffReductionRate", 0);
        if (reductionRate > 0) {
            double reduction = Math.min(tax * reductionRate, st.num("oneOffReductionCap"));
            tax -= reduction;
            out.steps.add(new Step("One-off tax reduction", "min(" + fmt(reductionRate * 100) + "% of tax, " + fmt(st.num("oneOffReductionCap")) + ")", -reduction));
        } else {
            out.notes.add("No one-off tax reduction has been announced for this year of assessment yet.");
        }
        out.tax = tax;
        out.notes.add("Salaries tax is assessed after the year ends and usually includes provisional tax for the next year; this shows the tax for one year of income.");
        return out;
    }

    /** Returns {employee, employer} annual MPF. Bonus is assumed paid in a single month. */
    static double[] mpf(double monthlyRelevant, double bonus, RuleBook.RuleVersion rule) {
        double rate = rule.num("rate"), min = rule.num("minRelevantIncome"), cap = rule.num("monthlyCap");
        double employerMonthly = Math.min(monthlyRelevant * rate, cap);
        double employeeMonthly = monthlyRelevant < min ? 0 : employerMonthly;
        double employee = employeeMonthly * 12;
        double employer = employerMonthly * 12;
        if (bonus > 0) {
            double bonusMonthIncome = monthlyRelevant + bonus;
            double bonusMonthContribution = Math.min(bonusMonthIncome * rate, cap);
            employer += bonusMonthContribution - employerMonthly;
            employee += (bonusMonthIncome < min ? 0 : bonusMonthContribution) - employeeMonthly;
        }
        return new double[]{employee, employer};
    }

    static double progressive(double netChargeable, RuleBook.RuleVersion rule) {
        double remaining = netChargeable, tax = 0;
        for (var band : rule.params().path("bands")) {
            double width = band.get(0).isNull() ? Double.MAX_VALUE : band.get(0).asDouble();
            double portion = Math.min(remaining, width);
            tax += portion * band.get(1).asDouble();
            remaining -= portion;
            if (remaining <= 0) break;
        }
        return tax;
    }
}
