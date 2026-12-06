package com.amilingo.platform.module.career.offer.engine;

import com.amilingo.platform.module.career.offer.dto.OfferDtos.CostDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.FxSnapshotDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.OfferDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.PayItemDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.RegionProfileDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.WorkConditionDto;
import com.amilingo.platform.module.career.offer.engine.CompareResult.Comparison;
import com.amilingo.platform.module.career.offer.engine.CompareResult.FactorScore;
import com.amilingo.platform.module.career.offer.engine.CompareResult.OfferResult;
import com.amilingo.platform.module.career.offer.engine.CompareResult.PeriodResult;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class OfferCompareEngineTest {

    static final LocalDate DATE = LocalDate.of(2026, 12, 5);
    public static final FxSnapshotDto FX = new FxSnapshotDto("fx", "2026-12-04", Map.of("CNY", 1.0, "HKD", 0.8509, "MOP", 0.8261), "test", false);
    static RuleBook rules;
    final OfferCompareEngine engine = new OfferCompareEngine();

    @BeforeAll
    static void loadRules() throws Exception {
        try (InputStream in = OfferCompareEngineTest.class.getResourceAsStream("/career/offer-rules/rules.json")) {
            rules = RuleBook.fromJson(new ObjectMapper().readTree(in));
        }
    }

    // ---------------------------------------------------------------- Mainland

    @Test
    void shanghaiThirteenMonthSalaryPicksLowerBonusMethod() {
        OfferDto sh = offer("sh", "MAINLAND_CHINA", "Shanghai", "CNY", List.of(base(20000.0, "MONTHLY", 13.0)), work(40.0, 30), profile("SHANGHAI", null));
        PeriodResult r = engine.evaluate(sh, null, rules, DATE).periods().get("TARGET_LONG_TERM");

        assertEquals(260000, r.grossCash(), 0.01);
        assertEquals(25200, r.employeeSocial(), 0.01, "20,000 x 10.5% x 12");
        assertEquals(16800, r.housingFundEmployee(), 0.01, "20,000 x 7% x 12");
        assertEquals(11880, r.tax(), 0.01, "separate bonus taxation (11,280 + 600) beats combined (14,680)");
        assertEquals(206120, r.netCash(), 0.01);
        assertEquals(1.0, r.fixedShare(), 1e-9);
        assertTrue(r.taxNotes().stream().anyMatch(n -> n.contains("taxed separately")));
    }

    @Test
    void socialInsuranceDependsOnCity() {
        OfferDto sh = offer("sh", "MAINLAND_CHINA", "Shanghai", "CNY", List.of(base(50000.0, "MONTHLY", 12.0)), work(40.0, 30), profile("SHANGHAI", null));
        OfferDto bj = offer("bj", "MAINLAND_CHINA", "Beijing", "CNY", List.of(base(50000.0, "MONTHLY", 12.0)), work(40.0, 30), profile("BEIJING", null));
        PeriodResult shr = engine.evaluate(sh, null, rules, DATE).periods().get("TARGET_LONG_TERM");
        PeriodResult bjr = engine.evaluate(bj, null, rules, DATE).periods().get("TARGET_LONG_TERM");

        assertEquals(37731 * 0.105 * 12, shr.employeeSocial(), 0.01, "Shanghai cap 37,731");
        assertEquals((36348 * 0.105 + 3) * 12, bjr.employeeSocial(), 0.01, "Beijing cap 36,348 plus RMB 3 serious illness levy");
        assertEquals(36348 * 0.12 * 12, bjr.housingFundEmployee(), 0.01, "Beijing default housing fund rate 12%");
    }

    @Test
    void unknownCityIsMissingNotNationalDefault() {
        OfferDto sz = offer("sz", "MAINLAND_CHINA", "Shenzhen", "CNY", List.of(base(20000.0, "MONTHLY", 12.0)), work(40.0, 30), profile(null, null));
        OfferResult r = engine.evaluate(sz, null, rules, DATE);
        assertNull(r.periods().get("TARGET_LONG_TERM").netCash());
        assertTrue(r.missing().stream().anyMatch(m -> m.contains("Social insurance base limits")));
    }

    @Test
    void probationAndSignOnAffectFirstYearOnly() {
        OfferDto o = offer("p", "MAINLAND_CHINA", "Shanghai", "CNY", List.of(base(20000.0, "MONTHLY", 12.0),
                item("SIGN_ON", "ONE_TIME", 30000.0, null, null, true)), work(40.0, 30), profile("SHANGHAI", null));
        o = withProbation(o, 3, 0.8);
        Map<String, PeriodResult> p = engine.evaluate(o, null, rules, DATE).periods();
        assertEquals(240000 - 20000 * 3 * 0.2 + 30000, p.get("TARGET_FIRST_YEAR").grossCash(), 0.01);
        assertEquals(240000, p.get("TARGET_LONG_TERM").grossCash(), 0.01);
        assertEquals(30000, p.get("TARGET_FIRST_YEAR").oneTimeCash(), 0.01);
    }

    @Test
    void bonusViewsAndEquityAreSeparated() {
        OfferDto o = offer("b", "MAINLAND_CHINA", "Shanghai", "CNY", List.of(base(20000.0, "MONTHLY", 12.0),
                item("PERFORMANCE_BONUS", "MONTHS_OF_BASE", null, 2.0, 4.0, false),
                equity(120000.0, 4)), work(40.0, 30), profile("SHANGHAI", null));
        Map<String, PeriodResult> p = engine.evaluate(o, null, rules, DATE).periods();
        assertEquals(240000, p.get("GUARANTEED_LONG_TERM").grossCash(), 0.01, "variable bonus is 0 in the guaranteed view");
        assertEquals(280000, p.get("TARGET_LONG_TERM").grossCash(), 0.01);
        assertEquals(320000, p.get("MAX_LONG_TERM").grossCash(), 0.01);
        assertEquals(30000, p.get("TARGET_LONG_TERM").equity(), 0.01, "120,000 over 4 years");
        assertEquals(240000.0 / 280000, p.get("TARGET_LONG_TERM").fixedShare(), 1e-9);
    }

    // ---------------------------------------------------------------- Hong Kong

    @Test
    void hongKongMpfAndLowerOfTwoTaxMethods() {
        OfferDto hk = offer("hk", "HONG_KONG", "Hong Kong", "HKD", List.of(base(30000.0, "MONTHLY", 13.0)), work(44.0, 40), hkProfile(null));
        PeriodResult r = engine.evaluate(hk, null, rules, DATE).periods().get("TARGET_LONG_TERM");
        assertEquals(390000, r.grossCash(), 0.01);
        assertEquals(18000, r.employeeSocial(), 0.01, "MPF capped at 1,500 a month, also in the double-pay month");
        assertEquals(20590, r.tax(), 0.01, "progressive 20,590 beats standard rate 55,800");
        assertEquals(351410, r.netCash(), 0.01);
    }

    @Test
    void hongKongHighEarnerPaysStandardRateAndUsesClaimedAllowances() {
        OfferDto rich = offer("hk2", "HONG_KONG", "Hong Kong", "HKD", List.of(base(500000.0, "MONTHLY", 12.0)), work(44.0, 40), hkProfile(null));
        PeriodResult r = engine.evaluate(rich, null, rules, DATE).periods().get("TARGET_LONG_TERM");
        double netIncome = 6_000_000 - 18000;
        assertEquals(5_000_000 * 0.15 + (netIncome - 5_000_000) * 0.16, r.tax(), 0.01);

        OfferDto married = offer("hk3", "HONG_KONG", "Hong Kong", "HKD", List.of(base(30000.0, "MONTHLY", 13.0)), work(44.0, 40), hkProfile(290000.0));
        PeriodResult m = engine.evaluate(married, null, rules, DATE).periods().get("TARGET_LONG_TERM");
        assertEquals(50000 * 0.02 + 32000 * 0.06, m.tax(), 0.01, "372,000 − 290,000 = 82,000 chargeable");
    }

    @Test
    void lowIncomeHongKongEmployeePaysNoMpfButEmployerDoes() {
        OfferDto hk = offer("hk4", "HONG_KONG", "Hong Kong", "HKD", List.of(base(7000.0, "MONTHLY", 12.0)), work(44.0, 40), hkProfile(null));
        PeriodResult r = engine.evaluate(hk, null, rules, DATE).periods().get("TARGET_LONG_TERM");
        assertEquals(0, r.employeeSocial(), 0.01);
        assertEquals(7000 * 0.05 * 12, r.benefitValue(), 0.01);
    }

    // ---------------------------------------------------------------- Macao

    @Test
    void macaoProfessionalTaxForResidentWithFourteenMonths() {
        OfferDto mo = offer("mo", "MACAO", "Macao", "MOP", List.of(base(20000.0, "MONTHLY", 14.0)), work(48.0, 20), macaoProfile("RESIDENT", "NOT_REQUIRED", null));
        PeriodResult r = engine.evaluate(mo, null, rules, DATE).periods().get("TARGET_LONG_TERM");
        assertEquals(280000, r.grossCash(), 0.01);
        assertEquals(3738, r.tax(), 0.01, "(1,400 + 1,600 + 2,340) x 70% on 75% of income");
        assertEquals(360, r.employeeSocial(), 0.01, "MOP 30 a month");
        assertEquals(275902, r.netCash(), 0.01);
    }

    @Test
    void macaoHourlyPayAndBlueCardIsNeverAssumedApproved() {
        OfferDto mo = offer("mo2", "MACAO", "Macao", "MOP", List.of(base(50.0, "HOURLY", null),
                item("SERVICE_CHARGE", "MONTHLY", null, 1500.0, null, false)), work(44.0, 20), macaoProfile("NON_RESIDENT", "EMPLOYER_SPONSORING", false));
        OfferResult r = engine.evaluate(mo, null, rules, DATE);
        PeriodResult t = r.periods().get("TARGET_LONG_TERM");
        assertEquals(50 * 44 * 52 + 18000, t.grossCash(), 0.01);
        assertEquals(0, t.employeeSocial(), 0.01, "non-residents are outside the mandatory scheme");
        assertEquals("LOW", r.visaCertainty(), "employer sponsoring without a confirmed quota is low certainty");
        assertTrue(r.risks().stream().anyMatch(k -> k.code().equals("BLUE_CARD")));

        OfferDto approved = offer("mo3", "MACAO", "Macao", "MOP", List.of(base(50.0, "HOURLY", null)), work(44.0, 20), macaoProfile("NON_RESIDENT", "APPROVED", true));
        assertEquals("HIGH", engine.evaluate(approved, null, rules, DATE).visaCertainty());
    }

    @Test
    void macaoResidencyMissingIsReported() {
        OfferDto mo = offer("mo4", "MACAO", "Macao", "MOP", List.of(base(20000.0, "MONTHLY", 12.0)), work(48.0, 20), null);
        OfferResult r = engine.evaluate(mo, null, rules, DATE);
        assertNull(r.periods().get("TARGET_LONG_TERM").netCash());
        assertTrue(r.missing().stream().anyMatch(m -> m.contains("residency")));
    }

    // ---------------------------------------------------------------- shared rules

    @Test
    void missingValuesAreNeverScoredAsZero() {
        OfferDto complete = offer("a", "HONG_KONG", "Hong Kong", "HKD", List.of(base(30000.0, "MONTHLY", 12.0)), work(44.0, 40), hkProfile(null));
        OfferDto noBase = offer("b", "HONG_KONG", "Hong Kong", "HKD", List.of(), work(null, null), hkProfile(null));
        Comparison c = engine.compare(List.of(complete, noBase), null, weights(), FX, rules, DATE,
                new OfferCompareEngine.Options("HKD", "TARGET", "LONG_TERM", true, false));
        OfferResult b = c.offers().get(1);
        FactorScore income = b.scores().stream().filter(s -> s.factor().equals("INCOME")).findFirst().orElseThrow();
        assertNull(income.score(), "no base salary means income is not scored, not scored 0");
        assertNull(b.periods().get("TARGET_LONG_TERM").grossCash());
        assertTrue(b.coverage() < 100);
        assertTrue(b.risks().stream().anyMatch(r -> r.code().equals("INCOME_INCOMPLETE")));
        assertTrue(b.missing().contains("Base salary"));
        assertTrue(b.missing().contains("Weekly working hours"));
    }

    @Test
    void crossRegionComparisonConvertsAtSavedRates() {
        OfferDto sh = offer("sh", "MAINLAND_CHINA", "Shanghai", "CNY", List.of(base(30000.0, "MONTHLY", 13.0)), work(40.0, 30), profile("SHANGHAI", null));
        OfferDto hk = offer("hk", "HONG_KONG", "Hong Kong", "HKD", List.of(base(35000.0, "MONTHLY", 13.0)), work(44.0, 40), hkProfile(null));
        OfferDto mo = offer("mo", "MACAO", "Macao", "MOP", List.of(base(30000.0, "MONTHLY", 14.0)), work(48.0, 20), macaoProfile("RESIDENT", "NOT_REQUIRED", null));
        Comparison c = engine.compare(List.of(sh, hk, mo), null, weights(), FX, rules, DATE,
                new OfferCompareEngine.Options("CNY", "TARGET", "LONG_TERM", true, false));
        assertEquals(3, c.ranking().size());
        assertEquals(0.8509, c.valueInCny().get("HKD"));
        FactorScore best = c.offers().stream().flatMap(o -> o.scores().stream()).filter(s -> s.factor().equals("INCOME"))
                .max((a, b) -> Double.compare(a.score(), b.score())).orElseThrow();
        assertEquals(10.0, best.score());
        assertEquals(100 * 0.8509, OfferCompareEngine.convert(100, "HKD", "CNY", FX), 1e-9);
        assertEquals(103 * 0.8261 / 0.8509, OfferCompareEngine.convert(103, "MOP", "HKD", FX), 1e-9);
        assertTrue(c.ruleCodes().containsAll(List.of("CN-SH-SI-2026-VERIFIED-20261205", "HK-SALARIES-TAX-2026-27-VERIFIED-20261205", "MO-PROFESSIONAL-TAX-2026-VERIFIED-20261205")));
    }

    @Test
    void historicalRuleVersionsAreReused() throws Exception {
        JsonNode future = new ObjectMapper().readTree("""
                {"code":"CN-SH-SI-2027","region":"MAINLAND_CHINA","kind":"SOCIAL_INSURANCE","city":"SHANGHAI",
                 "effectiveFrom":"2027-07-01","effectiveTo":null,
                 "params":{"baseMin":8000,"baseMax":40000,"employee":{"pension":0.08,"medical":0.02,"unemployment":0.005},
                           "employer":{"pension":0.16},"housingFundMin":3000,"housingFundMax":40000,
                           "housingFundRateDefault":0.07,"housingFundRateMin":0.05,"housingFundRateMax":0.07},"toVerify":[]}
                """);
        List<RuleBook.RuleVersion> all = new ArrayList<>(rules.versions());
        all.add(RuleBook.fromNode(future));
        RuleBook extended = new RuleBook(all);
        OfferDto rich = offer("sh", "MAINLAND_CHINA", "Shanghai", "CNY", List.of(base(50000.0, "MONTHLY", 12.0)), work(40.0, 30), profile("SHANGHAI", null));

        OfferResult now = engine.evaluate(rich, null, extended, DATE);
        OfferResult later = engine.evaluate(rich, null, extended, LocalDate.of(2027, 8, 1));
        assertTrue(now.ruleCodes().contains("CN-SH-SI-2026-VERIFIED-20261205"));
        assertTrue(later.ruleCodes().contains("CN-SH-SI-2027"));
        OfferResult replay = engine.evaluate(rich, null, extended.only(now.ruleCodes()), DATE);
        assertEquals(now.periods().get("TARGET_LONG_TERM").netCash(), replay.periods().get("TARGET_LONG_TERM").netCash());
    }

    @Test
    void weightsMustAddUpToHundred() {
        Map<String, Integer> bad = new LinkedHashMap<>(weights());
        bad.put("INCOME", 50);
        assertThrows(IllegalArgumentException.class, () -> OfferCompareEngine.validateWeights(bad));
        Map<String, Integer> unknown = new LinkedHashMap<>(weights());
        unknown.put("LUCK", 0);
        assertThrows(IllegalArgumentException.class, () -> OfferCompareEngine.validateWeights(unknown));
        OfferCompareEngine.validateWeights(weights());
    }

    @Test
    void hoursEffectiveHourlyAndCrossBorderCommute() {
        WorkConditionDto w = new WorkConditionDto(45.0, 5.0, "STANDARD", true, null, false, 1.0, 90, true, 12.0);
        OfferDto hk = offer("hk", "HONG_KONG", "Hong Kong", "HKD", List.of(base(30000.0, "MONTHLY", 12.0)), w, hkProfile(null));
        OfferResult r = engine.evaluate(hk, new CostDto("CROSS_BORDER", 6000.0, 2500.0, 3000.0, 500.0, 1000.0), rules, DATE);
        double weeks = 52 - (12 + 15) / 5.0;
        assertEquals(45 * weeks, r.hours().annualHours(), 1e-6);
        assertEquals(90 * 2 * 4 * weeks / 60, r.hours().commuteHoursAnnual(), 1e-6, "4 office days after 1 remote day");
        assertTrue(r.hours().commuteAdjustedHourly() < r.hours().effectiveHourly());
        PeriodResult t = r.periods().get("TARGET_LONG_TERM");
        assertEquals(13000 * 12, t.annualLivingCost(), 0.01);
        assertEquals(t.netCash() - 156000, t.costAdjustedNet(), 0.01);
        assertTrue(r.risks().stream().anyMatch(k -> k.code().equals("CROSS_BORDER")));
    }

    @Test
    void nineNineSixIsCountedAndFlagged() {
        WorkConditionDto w = new WorkConditionDto(null, null, "NINE_NINE_SIX", false, null, false, 0.0, 20, false, null);
        OfferDto o = offer("996", "MAINLAND_CHINA", "Shanghai", "CNY", List.of(base(20000.0, "MONTHLY", 12.0)), w, profile("SHANGHAI", null));
        OfferResult r = engine.evaluate(o, null, rules, DATE);
        assertEquals(72.0, r.hours().weeklyHours());
        assertTrue(r.risks().stream().anyMatch(k -> k.code().equals("LONG_HOURS")));
        assertTrue(r.risks().stream().anyMatch(k -> k.code().equals("UNPAID_OVERTIME")));
    }

    // ---------------------------------------------------------------- builders

    public static Map<String, Integer> weights() {
        Map<String, Integer> w = new LinkedHashMap<>();
        OfferCompareEngine.WEIGHT_FACTORS.forEach(f -> w.put(f, 0));
        w.put("INCOME", 40);
        w.put("STABILITY", 15);
        w.put("WORK_LIFE", 15);
        w.put("COMMUTE", 10);
        w.put("VISA", 10);
        w.put("BENEFITS", 10);
        return w;
    }

    public static OfferDto offer(String id, String region, String city, String currency, List<PayItemDto> pay, WorkConditionDto work, RegionProfileDto profile) {
        return new OfferDto(id, "Company " + id, "Analyst", "Tech", region, city, currency, "PERMANENT", "MANUAL", null, "VERIFIED", null,
                null, null, null, null, null, null, null, Map.of(), pay, List.of(), work, profile, List.of());
    }

    static OfferDto withProbation(OfferDto o, int months, double rate) {
        return new OfferDto(o.id(), o.company(), o.title(), o.industry(), o.region(), o.city(), o.currency(), o.contractType(), o.source(),
                o.sourceRef(), o.verificationStatus(), o.aiConfidence(), months, rate, null, null, null, null, null, o.ratings(),
                o.payItems(), o.benefits(), o.work(), o.regionProfile(), o.missingFields());
    }

    public static PayItemDto base(Double amount, String unit, Double months) {
        return new PayItemDto(null, "BASE", "Base salary", unit, amount, null, null, months, true, true, true, true, null, "CONFIRMED", null);
    }

    static PayItemDto item(String kind, String unit, Double guaranteed, Double target, Double max, boolean isGuaranteed) {
        return new PayItemDto(null, kind, kind, unit, guaranteed, target, max, null, isGuaranteed, null, true, true, null, "CONFIRMED", null);
    }

    static PayItemDto equity(Double total, int years) {
        return new PayItemDto(null, "EQUITY", "RSU", "ONE_TIME", null, total, null, null, false, true, true, false, years, "CONFIRMED", null);
    }

    public static WorkConditionDto work(Double weeklyHours, Integer commute) {
        return new WorkConditionDto(weeklyHours, 5.0, "STANDARD", true, null, false, 0.0, commute, false, null);
    }

    public static RegionProfileDto profile(String city, Double special) {
        return new RegionProfileDto(city, null, null, null, null, null, null, special, null, null, null, "NONE", "NOT_REQUIRED", null, null);
    }

    public static RegionProfileDto hkProfile(Double allowances) {
        return new RegionProfileDto(null, null, null, null, null, null, null, null, allowances, null, null, "NONE", "NOT_REQUIRED", null, null);
    }

    static RegionProfileDto macaoProfile(String residency, String status, Boolean quota) {
        return new RegionProfileDto(null, null, null, null, null, null, null, null, null, null, residency,
                "NON_RESIDENT".equals(residency) ? "BLUE_CARD" : "NONE", status, quota, null);
    }

    @SuppressWarnings("unused")
    private static void touch(Object o) {
        assertNotNull(o);
        assertFalse(false);
    }
}
