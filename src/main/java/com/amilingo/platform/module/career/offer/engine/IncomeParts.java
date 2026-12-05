package com.amilingo.platform.module.career.offer.engine;

import com.amilingo.platform.module.career.offer.dto.OfferDtos.OfferDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.PayItemDto;
import com.amilingo.platform.module.career.offer.engine.CompareResult.Step;

import java.util.ArrayList;
import java.util.List;

/**
 * Annualised income for one offer, one amount view and one period, before tax.
 * Null totals mean an input needed for that total is missing; the reason is in {@link #missing}.
 */
public final class IncomeParts {

    public static final String GUARANTEED = "GUARANTEED";
    public static final String TARGET = "TARGET";
    public static final String MAX = "MAX";
    public static final String FIRST_YEAR = "FIRST_YEAR";
    public static final String LONG_TERM = "LONG_TERM";

    /** Monthly base salary (used for social insurance and MPF). */
    public Double monthlyBase;
    /** Recurring taxable cash paid monthly: 12 months of base plus monthly taxable allowances. */
    public double wages;
    /** Taxable cash paid once or a few times a year: extra salary months, bonuses, commission. */
    public double bonus;
    /** Taxable one-time cash (first year only), e.g. sign-on bonus. */
    public double oneTimeTaxable;
    /** Cash that the user marked as not taxable. */
    public double nonTaxableCash;
    /** Annualised equity (non-cash), shown separately and never taxed in this estimate. */
    public double equity;
    public double fixedCash;
    public double variableCash;
    public double oneTimeCash;
    public final List<String> missing = new ArrayList<>();
    public final List<String> notes = new ArrayList<>();
    public final List<Step> steps = new ArrayList<>();

    public boolean complete() {
        return monthlyBase != null && missing.isEmpty();
    }

    public double grossCash() {
        return wages + bonus + oneTimeTaxable + nonTaxableCash;
    }

    public double taxableCash() {
        return wages + bonus + oneTimeTaxable;
    }

    /**
     * Builds the income for an offer.
     *
     * @param paidHoursPerYear used for hourly pay; null when weekly hours are unknown
     */
    public static IncomeParts build(OfferDto offer, String basis, String period, Double paidHoursPerYear) {
        IncomeParts p = new IncomeParts();
        boolean firstYear = FIRST_YEAR.equals(period);
        List<PayItemDto> items = offer.payItems() == null ? List.of() : offer.payItems();

        PayItemDto base = items.stream().filter(i -> "BASE".equals(i.kind())).findFirst().orElse(null);
        if (base == null) {
            p.missing.add("Base salary");
        } else {
            Double amount = amount(base, basis);
            if (amount == null) {
                p.missing.add("Base salary amount");
            } else if ("HOURLY".equals(base.unit())) {
                if (paidHoursPerYear == null) {
                    p.missing.add("Weekly hours (needed for hourly pay)");
                } else {
                    double annual = amount * paidHoursPerYear;
                    p.monthlyBase = annual / 12;
                    p.wages += annual;
                    p.fixedCash += annual;
                    p.steps.add(new Step("Base pay (hourly)", fmt(amount) + " x " + fmt(paidHoursPerYear) + " paid hours", annual));
                }
            } else if ("ANNUAL".equals(base.unit())) {
                double months = base.monthsPerYear() == null ? 12 : base.monthsPerYear();
                p.monthlyBase = amount / months;
                applyMonthly(p, p.monthlyBase, months);
            } else {
                double months = base.monthsPerYear() == null ? 12 : base.monthsPerYear();
                p.monthlyBase = amount;
                applyMonthly(p, amount, months);
            }
        }

        for (PayItemDto item : items) {
            if (item == base) continue;
            addItem(p, item, basis, firstYear, paidHoursPerYear);
        }

        if (firstYear && p.monthlyBase != null && offer.probationMonths() != null && offer.probationMonths() > 0) {
            if (offer.probationPayRate() == null) {
                p.missing.add("Probation pay rate (first-year figures assume full pay)");
            } else if (offer.probationPayRate() < 1) {
                double cut = p.monthlyBase * offer.probationMonths() * (1 - offer.probationPayRate());
                p.wages -= cut;
                p.fixedCash -= cut;
                p.steps.add(new Step("Probation pay reduction", offer.probationMonths() + " months x " + fmt(p.monthlyBase)
                        + " x " + pct(1 - offer.probationPayRate()), -cut));
            }
        }
        return p;
    }

    private static void applyMonthly(IncomeParts p, double monthly, double months) {
        double regular = monthly * Math.min(12, months);
        p.wages += regular;
        p.fixedCash += regular;
        p.steps.add(new Step("Base salary", fmt(monthly) + " x " + fmt(Math.min(12, months)) + " months", regular));
        if (months > 12) {
            double extra = monthly * (months - 12);
            p.bonus += extra;
            p.fixedCash += extra;
            p.steps.add(new Step("Guaranteed extra months (13th month / double pay)", fmt(monthly) + " x " + fmt(months - 12), extra));
        }
    }

    private static void addItem(IncomeParts p, PayItemDto item, String basis, boolean firstYear, Double paidHoursPerYear) {
        String label = item.label() == null || item.label().isBlank() ? item.kind() : item.label();
        Double amount = amount(item, basis);
        if (amount == null) {
            p.missing.add(label + " amount (" + basis.toLowerCase() + ")");
            return;
        }
        if ("EQUITY".equals(item.kind())) {
            // A grant is spread evenly over its vesting years and repeats in every year of that period.
            int years = item.vestingYears() == null ? 1 : item.vestingYears();
            double grant = "MONTHLY".equals(item.unit()) ? amount * 12 : amount;
            p.equity += grant / years;
            p.steps.add(new Step(label + " (non-cash)", fmt(grant) + (years > 1 ? " / " + years + " vesting years" : " per year"), grant / years));
            return;
        }
        boolean oneTime = "ONE_TIME".equals(item.unit()) || Boolean.FALSE.equals(item.recurring())
                || ("SIGN_ON".equals(item.kind()) || "RELOCATION".equals(item.kind())) && item.recurring() == null;
        if (oneTime && !firstYear) {
            return;   // one-off income does not repeat in a normal year
        }
        double annual;
        String formula;
        switch (item.unit()) {
            case "MONTHLY" -> {
                double months = item.monthsPerYear() == null ? 12 : item.monthsPerYear();
                annual = amount * months;
                formula = fmt(amount) + " x " + fmt(months) + " months";
            }
            case "HOURLY" -> {
                if (paidHoursPerYear == null) {
                    p.missing.add("Weekly hours (needed for " + label + ")");
                    return;
                }
                annual = amount * paidHoursPerYear;
                formula = fmt(amount) + " x " + fmt(paidHoursPerYear) + " hours";
            }
            case "MONTHS_OF_BASE" -> {
                if (p.monthlyBase == null) {
                    p.missing.add("Base salary (needed for " + label + ")");
                    return;
                }
                annual = amount * p.monthlyBase;
                formula = fmt(amount) + " months x " + fmt(p.monthlyBase);
            }
            default -> {
                annual = amount;
                formula = "annual amount";
            }
        }
        if (Boolean.FALSE.equals(item.cash())) {
            p.equity += annual;
            p.steps.add(new Step(label + " (non-cash)", formula, annual));
            return;
        }
        boolean guaranteed = isGuaranteed(item);
        if (oneTime) p.oneTimeCash += annual;
        else if (guaranteed) p.fixedCash += annual;
        else p.variableCash += annual;

        boolean taxable = !Boolean.FALSE.equals(item.taxable());
        if (!taxable) {
            p.nonTaxableCash += annual;
        } else if (oneTime) {
            p.oneTimeTaxable += annual;
        } else if ("MONTHLY".equals(item.unit()) || "HOURLY".equals(item.unit())) {
            p.wages += annual;
        } else {
            p.bonus += annual;
        }
        p.steps.add(new Step(label + (guaranteed ? "" : " (variable)") + (oneTime ? " (one-time)" : ""), formula, annual));
    }

    static boolean isGuaranteed(PayItemDto item) {
        if (item.guaranteed() != null) return item.guaranteed();
        return switch (item.kind()) {
            case "PERFORMANCE_BONUS", "COMMISSION", "SERVICE_CHARGE", "TIPS", "EQUITY" -> false;
            default -> true;
        };
    }

    /** Amount for the chosen view. Variable items count as 0 in the guaranteed view: that is a fact, not missing data. */
    static Double amount(PayItemDto item, String basis) {
        boolean guaranteed = isGuaranteed(item);
        Double g = item.guaranteedAmount(), t = item.targetAmount(), m = item.maxAmount();
        if (guaranteed) {
            return g != null ? g : t != null ? t : m;
        }
        return switch (basis) {
            case GUARANTEED -> g != null ? g : 0.0;
            case MAX -> m != null ? m : t != null ? t : g;
            default -> t != null ? t : g;
        };
    }

    static String fmt(double value) {
        return Math.abs(value - Math.rint(value)) < 1e-9 ? String.format("%,.0f", value) : String.format("%,.2f", value);
    }

    static String pct(double value) {
        return String.format("%.1f%%", value * 100);
    }
}
