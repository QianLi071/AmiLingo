package com.amilingo.platform.module.career.offer.engine;

import com.amilingo.platform.module.career.offer.dto.OfferDtos.OfferDto;
import com.amilingo.platform.module.career.offer.engine.CompareResult.Step;

import java.time.LocalDate;
import java.util.Optional;

import static com.amilingo.platform.module.career.offer.engine.IncomeParts.fmt;

/**
 * Macao: professional tax (25% standard deduction, cumulative 7%–12% table above the tax-free threshold,
 * then the yearly tax reduction) and the Social Security Fund contribution for residents.
 * Non-resident workers are outside the mandatory social security scheme; their employer pays a hiring fee instead.
 */
public class MacaoAdapter implements RegionAdapter {

    @Override
    public String region() {
        return "MACAO";
    }

    @Override
    public TaxOutcome apply(IncomeParts in, OfferDto offer, RuleBook rules, LocalDate date) {
        TaxOutcome out = new TaxOutcome();
        out.housingFundEmployee = 0.0;
        Optional<RuleBook.RuleVersion> taxRule = rules.find(region(), "INCOME_TAX", null, date);
        Optional<RuleBook.RuleVersion> ssRule = rules.find(region(), "SOCIAL_INSURANCE", null, date);
        if (taxRule.isEmpty() || ssRule.isEmpty()) {
            out.missing.add("No Macao professional tax or social security rules in force on " + date);
            out.employeeSocial = null;
            return out;
        }
        String residency = offer.regionProfile() == null ? null : offer.regionProfile().residency();
        if (residency == null) {
            out.missing.add("Macao residency (resident or non-resident worker)");
            out.employeeSocial = null;
        }
        if (in.monthlyBase == null) {
            out.employeeSocial = null;
            return out;
        }
        RuleBook.RuleVersion pt = taxRule.get();
        RuleBook.RuleVersion ss = ssRule.get();
        out.use(pt);
        out.use(ss);

        if ("RESIDENT".equals(residency)) {
            out.employeeSocial = ss.num("residentEmployeeMonthly") * 12;
            out.employerRetirement = ss.num("residentEmployerMonthly") * 12;
            out.steps.add(new Step("Social Security Fund (employee)", fmt(ss.num("residentEmployeeMonthly")) + " x 12", out.employeeSocial));
        } else if ("NON_RESIDENT".equals(residency)) {
            out.employeeSocial = 0.0;
            out.notes.add("Non-resident workers are not in the mandatory social security scheme; the employer pays a hiring fee of MOP "
                    + fmt(ss.num("nonResidentEmployerHiringFeeMonthly")) + " a month, which must not be deducted from your pay.");
        }

        double income = in.taxableCash();
        double deductionRate = pt.num("standardDeductionRate");
        double taxable = income * (1 - deductionRate);
        double gross = cumulative(taxable, pt);
        double reductionRate = pt.numOr("taxReductionRate", 0);
        double tax = gross * (1 - reductionRate);
        out.steps.add(new Step("Taxable income", fmt(income) + " x (1 − " + fmt(deductionRate * 100) + "% standard deduction)", taxable));
        out.steps.add(new Step("Professional tax before reduction", "cumulative table, tax-free up to " + fmt(pt.params().path("brackets").get(0).get(0).asDouble()), gross));
        if (reductionRate > 0) {
            out.steps.add(new Step("Tax reduction", fmt(reductionRate * 100) + "% of " + fmt(gross), -(gross - tax)));
        }
        out.tax = tax;
        return out;
    }

    /** Each band taxes only the slice of income inside it; the first band is the tax-free threshold. */
    static double cumulative(double taxable, RuleBook.RuleVersion rule) {
        double lower = 0, tax = 0;
        for (var b : rule.params().path("brackets")) {
            double upper = b.get(0).isNull() ? Double.MAX_VALUE : b.get(0).asDouble();
            if (taxable > lower) {
                tax += (Math.min(taxable, upper) - lower) * b.get(1).asDouble();
            }
            lower = upper;
        }
        return tax;
    }
}
