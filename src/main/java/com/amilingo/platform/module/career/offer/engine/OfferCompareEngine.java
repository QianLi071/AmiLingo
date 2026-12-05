package com.amilingo.platform.module.career.offer.engine;

import com.amilingo.platform.module.career.offer.dto.OfferDtos.BenefitDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.CostDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.FxSnapshotDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.OfferDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.RegionProfileDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.WorkConditionDto;
import com.amilingo.platform.module.career.offer.engine.CompareResult.Comparison;
import com.amilingo.platform.module.career.offer.engine.CompareResult.FactorScore;
import com.amilingo.platform.module.career.offer.engine.CompareResult.Hours;
import com.amilingo.platform.module.career.offer.engine.CompareResult.OfferResult;
import com.amilingo.platform.module.career.offer.engine.CompareResult.PeriodResult;
import com.amilingo.platform.module.career.offer.engine.CompareResult.Risk;
import com.amilingo.platform.module.career.offer.engine.CompareResult.Step;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static com.amilingo.platform.module.career.offer.engine.IncomeParts.fmt;

/**
 * Unified, deterministic comparison engine. Region adapters handle tax and contributions; everything else
 * (income views, hours, scoring, risks, FX) is shared. Missing inputs are reported, never replaced by 0.
 */
public class OfferCompareEngine {

    public static final List<String> WEIGHT_FACTORS = List.of(
            "INCOME", "STABILITY", "GROWTH", "WORK_LIFE", "COMMUTE", "BRAND", "INDUSTRY", "VISA", "REMOTE", "BENEFITS", "FAMILY");
    /** Shown for information; not part of the weighted composite. */
    public static final List<String> EXTRA_SCORES = List.of("ROLE_FIT", "CONTRACT");
    public static final List<String> BASES = List.of(IncomeParts.GUARANTEED, IncomeParts.TARGET, IncomeParts.MAX);
    public static final List<String> PERIODS = List.of(IncomeParts.FIRST_YEAR, IncomeParts.LONG_TERM);

    private final Map<String, RegionAdapter> adapters = new LinkedHashMap<>();

    public OfferCompareEngine() {
        for (RegionAdapter a : List.of(new MainlandAdapter(), new HongKongAdapter(), new MacaoAdapter())) {
            adapters.put(a.region(), a);
        }
    }

    public record Options(String baseCurrency, String scoreBasis, String scorePeriod, boolean afterTax, boolean includeEquity) {
    }

    public Comparison compare(List<OfferDto> offers, Map<String, CostDto> costs, Map<String, Integer> weights,
                              FxSnapshotDto fx, RuleBook rules, LocalDate asOf, Options opt) {
        validateWeights(weights);
        if (offers.size() < 2 || offers.size() > 5) {
            throw new IllegalArgumentException("Choose 2 to 5 offers to compare.");
        }
        for (OfferDto o : offers) {
            rate(fx, o.currency());
        }
        rate(fx, opt.baseCurrency());

        List<OfferResult> partial = new ArrayList<>();
        Map<String, Double> incomeValue = new LinkedHashMap<>();
        Map<String, Double> benefitValue = new LinkedHashMap<>();
        for (OfferDto offer : offers) {
            OfferResult r = evaluate(offer, costs == null ? null : costs.get(offer.id()), rules, asOf);
            partial.add(r);
            PeriodResult chosen = r.periods().get(opt.scoreBasis() + "_" + opt.scorePeriod());
            Double income = opt.afterTax()
                    ? (chosen.costAdjustedNet() != null ? chosen.costAdjustedNet() : chosen.netCash())
                    : chosen.grossCash();
            if (income != null && opt.includeEquity()) income += chosen.equity();
            incomeValue.put(offer.id(), income == null ? null : convert(income, offer.currency(), opt.baseCurrency(), fx));
            benefitValue.put(offer.id(), chosen.benefitValue() == null ? null : convert(chosen.benefitValue(), offer.currency(), opt.baseCurrency(), fx));
        }

        double maxIncome = incomeValue.values().stream().filter(Objects::nonNull).mapToDouble(d -> d).max().orElse(0);
        double maxBenefit = benefitValue.values().stream().filter(Objects::nonNull).mapToDouble(d -> d).max().orElse(0);
        List<OfferResult> scored = new ArrayList<>();
        Set<String> allCodes = new LinkedHashSet<>();
        for (int i = 0; i < offers.size(); i++) {
            OfferDto offer = offers.get(i);
            OfferResult r = partial.get(i);
            List<FactorScore> scores = scores(offer, r, incomeValue.get(offer.id()), maxIncome,
                    benefitValue.get(offer.id()), maxBenefit, weights, opt);
            List<Step> steps = new ArrayList<>();
            Double composite = composite(scores, steps);
            int coverage = scores.stream().filter(s -> s.score() != null && s.weight() != null).mapToInt(FactorScore::weight).sum();
            allCodes.addAll(r.ruleCodes());
            scored.add(new OfferResult(r.offerId(), r.company(), r.title(), r.region(), r.city(), r.currency(), r.periods(),
                    r.hours(), r.visaCertainty(), scores, composite, coverage, steps, r.risks(), r.missing(), r.ruleCodes(), r.toVerify()));
        }

        List<OfferResult> ranked = scored.stream().filter(o -> o.composite() != null)
                .sorted(Comparator.comparing(OfferResult::composite).reversed()).toList();
        List<String> ranking = ranked.stream().map(OfferResult::offerId).toList();
        String recommendation = recommend(ranked, scored);
        List<String> notes = new ArrayList<>(List.of(
                "All after-tax figures are estimates based on the rule versions listed; they are not tax advice.",
                "Converted at the saved exchange rates (" + fx.asOf() + "); later rate changes do not alter this report.",
                "Scores use the " + opt.scoreBasis().toLowerCase() + " " + opt.scorePeriod().replace('_', ' ').toLowerCase() + " view"
                        + (opt.afterTax() ? ", after tax and living costs where entered" : ", before tax") + (opt.includeEquity() ? ", including equity." : ", excluding equity.")));
        return new Comparison(asOf.toString(), opt.baseCurrency(), fx.valueInCny(), fx.asOf(), fx.source(), Boolean.TRUE.equals(fx.manual()),
                opt.scoreBasis(), opt.scorePeriod(), opt.includeEquity(), weights, scored, ranking, recommendation, notes, List.copyOf(allCodes));
    }

    // ---------------------------------------------------------------- per offer

    OfferResult evaluate(OfferDto offer, CostDto cost, RuleBook rules, LocalDate asOf) {
        RegionAdapter adapter = adapters.get(offer.region());
        if (adapter == null) throw new IllegalArgumentException("Unsupported region: " + offer.region());
        WorkConditionDto work = offer.work();
        Hours hours = hours(offer, rules, asOf);
        Double paidHours = work != null && work.weeklyHours() != null ? work.weeklyHours() * 52 : null;

        Map<String, PeriodResult> periods = new LinkedHashMap<>();
        Set<String> codes = new LinkedHashSet<>();
        Set<String> toVerify = new LinkedHashSet<>();
        Set<String> missing = new LinkedHashSet<>(hours.missing());
        Double annualCost = livingCost(cost, missing);
        for (String basis : BASES) {
            for (String period : PERIODS) {
                IncomeParts in = IncomeParts.build(offer, basis, period, paidHours);
                RegionAdapter.TaxOutcome tax = adapter.apply(in, offer, rules, asOf);
                codes.addAll(tax.ruleCodes);
                toVerify.addAll(tax.toVerify);
                List<String> periodMissing = new ArrayList<>(in.missing);
                periodMissing.addAll(tax.missing);
                missing.addAll(periodMissing);

                boolean incomeOk = in.monthlyBase != null && in.missing.stream().noneMatch(m -> m.startsWith("Base salary") || m.startsWith("Weekly hours"));
                Double gross = incomeOk ? in.grossCash() : null;
                Double net = gross != null && tax.tax != null && tax.employeeSocial != null && tax.housingFundEmployee != null
                        ? gross - tax.tax - tax.employeeSocial - tax.housingFundEmployee : null;
                Double benefits = incomeOk ? benefitTotal(offer.benefits(), missing) + tax.employerCashLikeBenefit : null;
                Double adjusted = net != null && annualCost != null ? net - annualCost : null;
                Double fixedShare = gross != null && gross > 0 ? in.fixedCash / gross : null;

                List<Step> steps = new ArrayList<>(in.steps);
                steps.addAll(tax.steps);
                if (net != null) steps.add(new Step("Estimated take-home cash", fmt(gross) + " − tax − employee contributions", net));
                if (adjusted != null) steps.add(new Step("Cost-adjusted take-home", fmt(net) + " − " + fmt(annualCost) + " living costs", adjusted));
                List<String> taxNotes = new ArrayList<>(in.notes);
                taxNotes.addAll(tax.notes);
                if (in.equity > 0) taxNotes.add("Equity is shown at the value you entered, spread over its vesting period; tax at vesting is not estimated.");

                periods.put(basis + "_" + period, new PeriodResult(basis, period, gross, incomeOk ? in.fixedCash : null,
                        incomeOk ? in.variableCash : null, incomeOk ? in.oneTimeCash : null, in.equity,
                        tax.employeeSocial, tax.housingFundEmployee, tax.tax, net, tax.employerRetirement, benefits,
                        annualCost, adjusted, fixedShare, taxNotes, steps, periodMissing));
            }
        }
        PeriodResult longTerm = periods.get(IncomeParts.TARGET + "_" + IncomeParts.LONG_TERM);
        Hours withRates = hourlyRates(hours, longTerm.netCash());
        String visa = visaCertainty(offer);
        List<Risk> risks = risks(offer, periods, withRates, visa, toVerify);
        return new OfferResult(offer.id(), offer.company(), offer.title(), offer.region(), offer.city(), offer.currency(),
                periods, withRates, visa, List.of(), null, 0, List.of(), risks, List.copyOf(missing), List.copyOf(codes), List.copyOf(toVerify));
    }

    Hours hours(OfferDto offer, RuleBook rules, LocalDate asOf) {
        WorkConditionDto w = offer.work();
        List<String> assumptions = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        Double weekly = w == null ? null : w.weeklyHours();
        if (weekly == null && w != null && "NINE_NINE_SIX".equals(w.schedule())) {
            weekly = 72.0;
            assumptions.add("996 schedule counted as 72 hours a week (9am–9pm, 6 days).");
        }
        if (weekly == null) missing.add("Weekly working hours");
        double daysPerWeek = w != null && w.daysPerWeek() != null ? w.daysPerWeek()
                : w != null && "BIG_SMALL_WEEK".equals(w.schedule()) ? 5.5 : w != null && "NINE_NINE_SIX".equals(w.schedule()) ? 6 : 5;
        RuleBook.RuleVersion taxRule = rules.find(offer.region(), "INCOME_TAX", null, asOf).orElse(null);
        double holidays = taxRule == null ? 0 : taxRule.numOr("publicHolidays", 0);
        Double leave = w == null ? null : w.annualLeaveDays();
        if (leave == null) {
            leave = taxRule == null ? 0 : taxRule.numOr("statutoryAnnualLeave", 0);
            assumptions.add("Annual leave not stated: statutory minimum of " + fmt(leave) + " days assumed.");
        }
        double workingWeeks = 52 - (leave + holidays) / daysPerWeek;
        assumptions.add(fmt(holidays) + " public holidays and " + fmt(leave) + " leave days: " + String.format("%.1f", workingWeeks) + " working weeks.");
        Double annualHours = weekly == null ? null : weekly * workingWeeks;

        Double commuteAnnual = null;
        if (w == null || w.commuteMinutesOneWay() == null) {
            missing.add("Commute time");
        } else {
            double remote = w.remoteDaysPerWeek() == null ? 0 : w.remoteDaysPerWeek();
            double officeDays = Math.max(0, daysPerWeek - remote);
            commuteAnnual = w.commuteMinutesOneWay() * 2 * officeDays * workingWeeks / 60;
        }
        return new Hours(weekly, workingWeeks, annualHours, commuteAnnual, null, null, assumptions, missing);
    }

    static Hours hourlyRates(Hours h, Double netAnnual) {
        Double hourly = netAnnual != null && h.annualHours() != null && h.annualHours() > 0 ? netAnnual / h.annualHours() : null;
        Double withCommute = hourly != null && h.commuteHoursAnnual() != null ? netAnnual / (h.annualHours() + h.commuteHoursAnnual()) : null;
        return new Hours(h.weeklyHours(), h.workingWeeks(), h.annualHours(), h.commuteHoursAnnual(), hourly, withCommute, h.assumptions(), h.missing());
    }

    static Double livingCost(CostDto cost, Set<String> missing) {
        if (cost == null) {
            missing.add("Living-cost scenario");
            return null;
        }
        Double[] parts = {cost.rent(), cost.transport(), cost.food(), cost.medical(), cost.other()};
        double total = 0;
        boolean any = false;
        for (Double p : parts) {
            if (p != null) {
                total += p;
                any = true;
            }
        }
        if (!any) {
            missing.add("Living-cost scenario");
            return null;
        }
        if (cost.rent() == null) missing.add("Rent in living-cost scenario");
        return total * 12;
    }

    static double benefitTotal(List<BenefitDto> benefits, Set<String> missing) {
        double total = 0;
        for (BenefitDto b : benefits == null ? List.<BenefitDto>of() : benefits) {
            if (b.annualValue() == null) {
                missing.add("Value of " + (b.label() == null ? b.type().toLowerCase() : b.label()));
            } else {
                total += b.annualValue();
            }
        }
        return total;
    }

    static String visaCertainty(OfferDto offer) {
        RegionProfileDto p = offer.regionProfile();
        String status = p == null ? null : p.workPermitStatus();
        if (status == null || "UNKNOWN".equals(status)) return "UNKNOWN";
        boolean blueCard = "MACAO".equals(offer.region()) && p != null
                && ("NON_RESIDENT".equals(p.residency()) || "BLUE_CARD".equals(p.workPermitType()));
        return switch (status) {
            case "NOT_REQUIRED", "HELD", "APPROVED" -> "HIGH";
            // Willingness to hire non-locals is not an approval: a Macao blue card stays uncertain until approved.
            case "EMPLOYER_SPONSORING" -> blueCard ? (Boolean.TRUE.equals(p.employerQuotaConfirmed()) ? "MEDIUM" : "LOW") : "MEDIUM";
            case "APPLICATION_PENDING" -> blueCard ? "LOW" : "MEDIUM";
            default -> "LOW";
        };
    }

    // ---------------------------------------------------------------- scoring

    List<FactorScore> scores(OfferDto offer, OfferResult r, Double income, double maxIncome, Double benefits, double maxBenefit,
                             Map<String, Integer> weights, Options opt) {
        PeriodResult chosen = r.periods().get(opt.scoreBasis() + "_" + opt.scorePeriod());
        WorkConditionDto w = offer.work();
        Map<String, Integer> ratings = offer.ratings() == null ? Map.of() : offer.ratings();
        List<FactorScore> out = new ArrayList<>();

        out.add(score("INCOME", income != null && maxIncome > 0 ? Math.max(0, 10 * income / maxIncome) : null, weights,
                income == null ? "Income could not be calculated" : fmt(income) + " " + opt.baseCurrency() + " vs best " + fmt(maxIncome), "CALCULATED"));

        Double stability = null;
        String stabilityBasis = "Fixed share unknown";
        if (chosen.fixedShare() != null) {
            double s = 10;
            List<String> why = new ArrayList<>();
            if (chosen.fixedShare() < 0.5) { s -= 4; why.add("fixed pay under 50%"); }
            else if (chosen.fixedShare() < 0.7) { s -= 2; why.add("fixed pay under 70%"); }
            s -= contractPenalty(offer, why);
            stability = Math.max(0, s);
            stabilityBasis = "Fixed share " + String.format("%.0f%%", chosen.fixedShare() * 100) + (why.isEmpty() ? "" : "; " + String.join(", ", why));
        }
        out.add(score("STABILITY", stability, weights, stabilityBasis, "CALCULATED"));
        out.add(rated("GROWTH", ratings, weights));

        Double wlb = null;
        String wlbBasis = "Weekly hours unknown";
        if (r.hours().weeklyHours() != null) {
            double s = 10 - Math.max(0, r.hours().weeklyHours() - 40) * 0.4;
            if (w != null && "NINE_NINE_SIX".equals(w.schedule())) s = Math.min(s, 2);
            if (w != null && Boolean.TRUE.equals(w.nightShift())) s -= 1;
            if (w != null && w.annualLeaveDays() != null) s += Math.min(1.5, Math.max(0, (w.annualLeaveDays() - 10) * 0.1));
            wlb = Math.max(0, Math.min(10, s));
            wlbBasis = fmt(r.hours().weeklyHours()) + " h/week" + (w != null && w.annualLeaveDays() != null ? ", " + fmt(w.annualLeaveDays()) + " leave days" : "");
        }
        out.add(score("WORK_LIFE", wlb, weights, wlbBasis, "CALCULATED"));

        Double commute = null;
        String commuteBasis = "Commute unknown";
        if (w != null && w.commuteMinutesOneWay() != null) {
            double s = 10 - w.commuteMinutesOneWay() / 9.0 - (Boolean.TRUE.equals(w.crossBorder()) ? 2 : 0);
            commute = Math.max(0, Math.min(10, s));
            commuteBasis = w.commuteMinutesOneWay() + " min one way" + (Boolean.TRUE.equals(w.crossBorder()) ? ", cross-border" : "");
        }
        out.add(score("COMMUTE", commute, weights, commuteBasis, "CALCULATED"));
        out.add(rated("BRAND", ratings, weights));
        out.add(rated("INDUSTRY", ratings, weights));

        Double visa = switch (r.visaCertainty()) {
            case "HIGH" -> 10.0;
            case "MEDIUM" -> 6.0;
            case "LOW" -> 2.0;
            default -> null;
        };
        out.add(score("VISA", visa, weights, "Work permit certainty: " + r.visaCertainty().toLowerCase(), "CALCULATED"));
        Double remote = w == null || w.remoteDaysPerWeek() == null ? null : Math.min(10, w.remoteDaysPerWeek() * 2);
        out.add(score("REMOTE", remote, weights, remote == null ? "Remote days unknown" : fmt(w.remoteDaysPerWeek()) + " remote days/week", "CALCULATED"));
        Double benefitScore = benefits == null ? null : maxBenefit > 0 ? Double.valueOf(10 * benefits / maxBenefit) : Double.valueOf(0);
        out.add(score("BENEFITS", benefitScore, weights,
                benefits == null ? "Benefit value unknown" : fmt(benefits) + " " + opt.baseCurrency() + " vs best " + fmt(maxBenefit), "CALCULATED"));
        out.add(rated("FAMILY", ratings, weights));

        Integer fit = ratings.get("ROLE_FIT");
        out.add(new FactorScore("ROLE_FIT", fit == null ? null : fit * 2.0, null, null, fit == null ? "Not rated" : "Your rating " + fit + "/5", "SUBJECTIVE"));
        List<String> why = new ArrayList<>();
        double contract = Math.max(0, 10 - contractPenalty(offer, why) * 2);
        out.add(new FactorScore("CONTRACT", contract, null, null, why.isEmpty() ? "No contract red flags entered" : String.join(", ", why), "CALCULATED"));
        return out;
    }

    private static double contractPenalty(OfferDto offer, List<String> why) {
        double p = 0;
        if ("FIXED_TERM".equals(offer.contractType())) { p += 1; why.add("fixed-term contract"); }
        if ("INTERNSHIP".equals(offer.contractType()) || "PART_TIME".equals(offer.contractType())) { p += 2; why.add(offer.contractType().toLowerCase().replace('_', '-')); }
        if (offer.probationMonths() != null && offer.probationMonths() > 3) { p += 1; why.add(offer.probationMonths() + "-month probation"); }
        if (offer.nonCompeteMonths() != null && offer.nonCompeteMonths() > 0 && !Boolean.TRUE.equals(offer.nonCompetePaid())) { p += 1; why.add("unpaid non-compete"); }
        return p;
    }

    private static FactorScore score(String factor, Double value, Map<String, Integer> weights, String basis, String kind) {
        Integer weight = weights.getOrDefault(factor, 0);
        Double rounded = value == null ? null : Math.round(value * 10) / 10.0;
        return new FactorScore(factor, rounded, weight, rounded == null ? null : rounded * weight / 100.0, basis, kind);
    }

    private static FactorScore rated(String factor, Map<String, Integer> ratings, Map<String, Integer> weights) {
        Integer rating = ratings.get(factor);
        return score(factor, rating == null ? null : rating * 2.0, weights, rating == null ? "Not rated yet" : "Your rating " + rating + "/5", "SUBJECTIVE");
    }

    /** Weighted average over the factors that could be scored; unscored factors are excluded, never counted as 0. */
    static Double composite(List<FactorScore> scores, List<Step> steps) {
        double total = 0, weightSum = 0;
        for (FactorScore s : scores) {
            if (s.weight() == null || s.weight() == 0) continue;
            if (s.score() == null) {
                steps.add(new Step(s.factor() + " not scored", "weight " + s.weight() + "% left out", null));
                continue;
            }
            total += s.score() * s.weight();
            weightSum += s.weight();
            steps.add(new Step(s.factor(), s.score() + " x " + s.weight() + "%", s.score() * s.weight() / 100.0));
        }
        if (weightSum == 0) return null;
        double value = total / weightSum * 10;
        steps.add(new Step("Composite (0–100)", "sum(score x weight) / " + fmt(weightSum) + "% scored weight x 10", value));
        return Math.round(value * 10) / 10.0;
    }

    static String recommend(List<OfferResult> ranked, List<OfferResult> all) {
        if (ranked.isEmpty()) return "Not enough information to rank these offers yet. Fill in the items marked \"to confirm\".";
        OfferResult top = ranked.getFirst();
        StringBuilder text = new StringBuilder();
        if (ranked.size() > 1 && top.composite() - ranked.get(1).composite() < 5) {
            text.append("Too close to call: ").append(top.company()).append(" (").append(top.composite()).append(") and ")
                    .append(ranked.get(1).company()).append(" (").append(ranked.get(1).composite())
                    .append(") are within 5 points under your weights. Check the factor scores, risks and missing items before deciding.");
        } else {
            text.append(top.company()).append(" · ").append(top.title()).append(" scores highest under your weights (")
                    .append(top.composite()).append("/100). This reflects your priorities, not an instruction to accept it.");
        }
        long incomplete = all.stream().filter(o -> o.coverage() < 100).count();
        if (incomplete > 0) {
            text.append(" ").append(incomplete).append(" offer(s) are scored on part of your weights because some factors are missing.");
        }
        return text.toString();
    }

    // ---------------------------------------------------------------- risks

    List<Risk> risks(OfferDto offer, Map<String, PeriodResult> periods, Hours hours, String visa, Set<String> toVerify) {
        List<Risk> risks = new ArrayList<>();
        PeriodResult target = periods.get(IncomeParts.TARGET + "_" + IncomeParts.LONG_TERM);
        if (target.grossCash() == null) {
            risks.add(new Risk("HIGH", "INCOME_INCOMPLETE", "Base pay or hours are missing, so income and tax cannot be estimated."));
        } else if (target.fixedShare() != null && target.fixedShare() < 0.6) {
            risks.add(new Risk("MEDIUM", "VARIABLE_PAY", String.format("Only %.0f%% of target cash is fixed; ask how bonuses and commission were actually paid last year.", target.fixedShare() * 100)));
        }
        if ("MAINLAND_CHINA".equals(offer.region())) {
            if (offer.probationMonths() != null && offer.probationMonths() > 6) {
                risks.add(new Risk("HIGH", "PROBATION_LENGTH", "Mainland probation cannot exceed 6 months (Labour Contract Law); confirm the contract length and probation terms."));
            }
            if (offer.probationPayRate() != null && offer.probationPayRate() < 0.8) {
                risks.add(new Risk("HIGH", "PROBATION_PAY", "Mainland probation pay must be at least 80% of the agreed wage; this offer is below that."));
            }
        }
        WorkConditionDto w = offer.work();
        if (w != null && ("NINE_NINE_SIX".equals(w.schedule()) || hours.weeklyHours() != null && hours.weeklyHours() > 55)) {
            risks.add(new Risk("MEDIUM", "LONG_HOURS", "Very long hours: check whether overtime is paid and how it is recorded."));
        }
        if (w != null && Boolean.FALSE.equals(w.overtimePaid()) && hours.weeklyHours() != null && hours.weeklyHours() > 44) {
            risks.add(new Risk("MEDIUM", "UNPAID_OVERTIME", "Overtime is not paid although hours exceed 44 a week."));
        }
        if (offer.nonCompeteMonths() != null && offer.nonCompeteMonths() > 0 && !Boolean.TRUE.equals(offer.nonCompetePaid())) {
            risks.add(new Risk("MEDIUM", "NON_COMPETE", "Non-compete without stated compensation: ask what is paid during the restricted period."));
        }
        if ("MACAO".equals(offer.region()) && offer.regionProfile() != null && "NON_RESIDENT".equals(offer.regionProfile().residency())
                && !"HIGH".equals(visa)) {
            risks.add(new Risk("HIGH", "BLUE_CARD", "Blue card not approved yet. An employer that interviews non-local applicants has not secured a quota or approval; do not resign elsewhere until the work permit is approved."));
        }
        if ("HONG_KONG".equals(offer.region()) && offer.regionProfile() != null && !"HIGH".equals(visa) && !"UNKNOWN".equals(visa)) {
            risks.add(new Risk("HIGH", "HK_VISA", "Hong Kong employment visa or talent scheme not approved yet; the offer depends on Immigration Department approval."));
        }
        if ("UNKNOWN".equals(visa)) {
            risks.add(new Risk("INFO", "VISA_UNKNOWN", "Work permit status not entered."));
        }
        if (w != null && Boolean.TRUE.equals(w.crossBorder())) {
            risks.add(new Risk("INFO", "CROSS_BORDER", "Cross-border commute: check border crossing time, tax residence and medical coverage on both sides."));
        }
        boolean discretionaryBonus = offer.payItems() != null && offer.payItems().stream()
                .anyMatch(i -> "PERFORMANCE_BONUS".equals(i.kind()) && !IncomeParts.isGuaranteed(i));
        if (discretionaryBonus) {
            risks.add(new Risk("INFO", "BONUS_DISCRETIONARY", "Performance bonus is not guaranteed; ask for the payout rule and last year's actual payout in writing."));
        }
        if (!toVerify.isEmpty()) {
            risks.add(new Risk("INFO", "RULES_TO_VERIFY", "Some rule values are not yet confirmed in an official source: " + String.join("; ", toVerify)));
        }
        return risks;
    }

    // ---------------------------------------------------------------- weights and FX

    public static void validateWeights(Map<String, Integer> weights) {
        if (weights == null || weights.isEmpty()) throw new IllegalArgumentException("Set your priority weights first.");
        for (var e : weights.entrySet()) {
            if (!WEIGHT_FACTORS.contains(e.getKey())) throw new IllegalArgumentException("Unknown weight factor: " + e.getKey());
            if (e.getValue() == null || e.getValue() < 0 || e.getValue() > 100) throw new IllegalArgumentException("Each weight must be between 0 and 100.");
        }
        int sum = weights.values().stream().mapToInt(Integer::intValue).sum();
        if (sum != 100) throw new IllegalArgumentException("Weights must add up to 100% (now " + sum + "%).");
    }

    static double rate(FxSnapshotDto fx, String currency) {
        Double r = fx.valueInCny() == null ? null : fx.valueInCny().get(currency);
        if (r == null || r <= 0) throw new IllegalArgumentException("Exchange rate for " + currency + " is missing.");
        return r;
    }

    public static double convert(double amount, String from, String to, FxSnapshotDto fx) {
        return amount * rate(fx, from) / rate(fx, to);
    }
}
