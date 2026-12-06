package com.amilingo.platform.module.career.offer.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.infra.ai.AiGateway;
import com.amilingo.platform.module.career.offer.engine.CompareResult.Comparison;
import com.amilingo.platform.module.career.offer.engine.CompareResult.OfferResult;
import com.amilingo.platform.module.career.offer.engine.CompareResult.PeriodResult;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AI explanation of a finished comparison, guided by the ASu "offer" skill (Hisn00w/ASu-skills, MIT).
 * The AI receives only the computed facts and may not produce new numbers; any number it writes that is not
 * in the input is flagged for the user.
 */
@Service
public class OfferAdviceService {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Statement(String kind, String text) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record OfferAdvice(String offerId, String company, List<String> gives, List<String> givesUp, List<String> hrQuestions,
                              List<String> negotiation, List<String> contractRisks) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Advice(String summary, String recommendation, List<Statement> statements, List<OfferAdvice> offers,
                         List<String> uncertainties, List<String> unverifiedNumbers, String disclaimer) {
    }

    private static final List<String> SKILL_FILES = List.of("career/skills/offer/SKILL.md", "career/skills/offer/references/offer-decision.md");
    private static final Pattern NUMBER = Pattern.compile("\\d[\\d,]*(?:\\.\\d+)?");

    static final String CONTRACT = """
            ---

            # Web integration notes (added by the AmiLingo career module)

            You are running in decision mode of /offer inside a web page. The comparison below was already calculated by
            deterministic code: incomes, taxes, contributions, hours, scores and weights are facts of the calculation.
            Do not recalculate, adjust or add any number, tax rate, salary, benefit or exchange rate.
            Every amount is written with its currency; always quote the currency exactly as given and never relabel it. Do not predict visa or
            work-permit outcomes and do not give opinions about a company's reputation. Use only the data given.

            Write everything in English. Label every statement in `statements` with its kind:
            FACT (stated in the offer), CALCULATION (computed by the engine), ESTIMATE (an engine estimate such as after-tax pay),
            or OPINION (your judgement based on the user's weights). Keep opinions few and tied to the user's weights.

            Return exactly one JSON object:
            {
              "summary": "two or three sentences",
              "recommendation": "preference-based: what the user's own weights point to, what they give up, never an instruction",
              "statements": [ { "kind": "FACT | CALCULATION | ESTIMATE | OPINION", "text": "..." } ],
              "offers": [ { "offerId": "...", "company": "...",
                            "gives": [ "what choosing this offer gains versus the others" ],
                            "givesUp": [ "what choosing it gives up" ],
                            "hrQuestions": [ "questions to ask this employer's HR before deciding, targeting missing items and risks" ],
                            "negotiation": [ "realistic negotiation points for this offer, with the reason" ],
                            "contractRisks": [ "contract or work-permit points to clarify" ] } ],
              "uncertainties": [ "items that cannot be known before joining and how they could change the ranking" ]
            }
            """;

    private final AiGateway ai;
    private final ObjectMapper json;
    private volatile String skill;

    public OfferAdviceService(AiGateway ai, ObjectMapper json) {
        this.ai = ai;
        this.json = json;
    }

    public Advice advise(Comparison c) {
        String facts = facts(c);
        Advice raw;
        try {
            raw = ai.chatJson(skill() + "\n\n" + CONTRACT, facts, Advice.class);
        } catch (RuntimeException firstFailure) {
            try {
                raw = ai.chatJson(skill() + "\n\n" + CONTRACT
                                + "\n\nYour previous response was not valid JSON. Return only the JSON object, with every array and object closed correctly.",
                        facts, Advice.class);
            } catch (RuntimeException retryFailure) {
                throw new ApiException(HttpStatus.BAD_GATEWAY,
                        "The AI advice could not be read. Please try again in a moment.");
            }
        }
        if (raw == null) throw new ApiException(HttpStatus.BAD_GATEWAY, "The AI did not return advice. Please try again.");
        Set<String> known = numbers(facts);
        Set<String> unknown = new LinkedHashSet<>();
        String output = json.writeValueAsString(raw);
        Matcher m = NUMBER.matcher(output);
        while (m.find()) {
            String n = m.group().replace(",", "");
            if (n.length() > 2 && !known.contains(n) && !known.contains(trimZeros(n))) unknown.add(m.group());
        }
        List<Statement> statements = raw.statements() == null ? List.of() : raw.statements().stream()
                .filter(s -> s != null && s.text() != null)
                .map(s -> new Statement(List.of("FACT", "CALCULATION", "ESTIMATE", "OPINION").contains(s.kind()) ? s.kind() : "OPINION", s.text()))
                .limit(20).toList();
        return new Advice(raw.summary(), raw.recommendation(), statements, raw.offers() == null ? List.of() : raw.offers(),
                raw.uncertainties() == null ? List.of() : raw.uncertainties(), List.copyOf(unknown),
                "Generated by AI from the calculated comparison, following the open-source offer skill. Numbers marked "
                        + "\"not in the calculation\" did not come from the engine; check them before relying on them. This is not tax, legal or immigration advice.");
    }

    /** Compact fact sheet: only engine outputs and offer facts, so the AI cannot see anything it could misquote. */
    String facts(Comparison c) {
        Map<String, Object> sheet = new LinkedHashMap<>();
        sheet.put("baseCurrency", c.baseCurrency());
        sheet.put("exchangeRates (CNY value of 1 unit)", c.valueInCny());
        sheet.put("scoreView", c.scoreBasis() + " " + c.scorePeriod());
        sheet.put("userWeights (percent)", c.weights());
        sheet.put("ranking", c.ranking());
        sheet.put("engineRecommendation", c.recommendation());
        List<Map<String, Object>> offers = new ArrayList<>();
        for (OfferResult o : c.offers()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("offerId", o.offerId());
            m.put("company", o.company());
            m.put("title", o.title());
            m.put("region", o.region() + (o.city() == null ? "" : " / " + o.city()));
            m.put("currency", o.currency());
            PeriodResult t = o.periods().get("TARGET_LONG_TERM");
            PeriodResult g = o.periods().get("GUARANTEED_LONG_TERM");
            PeriodResult f = o.periods().get("TARGET_FIRST_YEAR");
            m.put("guaranteedGrossAnnual", money(g.grossCash(), o.currency(), c));
            m.put("targetGrossAnnual", money(t.grossCash(), o.currency(), c));
            m.put("firstYearTargetGross", money(f.grossCash(), o.currency(), c));
            m.put("estimatedTaxAnnual", money(t.tax(), o.currency(), c));
            m.put("employeeContributionsAnnual", money(sum(t.employeeSocial(), t.housingFundEmployee()), o.currency(), c));
            m.put("estimatedTakeHomeAnnual", money(t.netCash(), o.currency(), c));
            m.put("costAdjustedTakeHomeAnnual", money(t.costAdjustedNet(), o.currency(), c));
            m.put("benefitValueAnnual", money(t.benefitValue(), o.currency(), c));
            m.put("fixedShareOfCash", t.fixedShare() == null ? null : Math.round(t.fixedShare() * 100) + "%");
            m.put("weeklyHours", o.hours().weeklyHours());
            m.put("effectiveHourlyTakeHome", money(o.hours().effectiveHourly(), o.currency(), c));
            m.put("visaCertainty", o.visaCertainty());
            m.put("compositeScore", o.composite());
            m.put("weightCoverage", o.coverage() + "%");
            m.put("factorScores", o.scores().stream().map(s -> s.factor() + "=" + (s.score() == null ? "not scored" : s.score()) + " (" + s.basis() + ")").toList());
            m.put("risks", o.risks().stream().map(r -> r.level() + ": " + r.message()).toList());
            m.put("missing", o.missing());
            offers.add(m);
        }
        sheet.put("offers", offers);
        return "Comparison facts:\n" + json.writeValueAsString(sheet);
    }

    private String skill() {
        String cached = skill;
        if (cached != null) return cached;
        StringBuilder b = new StringBuilder();
        for (String file : SKILL_FILES) {
            try (InputStream in = new ClassPathResource(file).getInputStream()) {
                if (!b.isEmpty()) b.append("\n\n---\n\n# Reference file: ").append(file).append("\n\n");
                b.append(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Offer advice rules are missing.");
            }
        }
        skill = b.toString();
        return skill;
    }

    static Set<String> numbers(String text) {
        Set<String> set = new LinkedHashSet<>();
        Matcher m = NUMBER.matcher(text);
        while (m.find()) {
            String n = m.group().replace(",", "");
            set.add(n);
            set.add(trimZeros(n));
            try {
                double d = Double.parseDouble(n);
                set.add(String.valueOf(Math.round(d)));
                set.add(String.format("%.1f", d));
            } catch (NumberFormatException ignored) {
                // not a number
            }
        }
        return set;
    }

    private static String trimZeros(String n) {
        return n.contains(".") ? n.replaceAll("0+$", "").replaceAll("\\.$", "") : n;
    }

    /** "412,830 HKD (= 351,277 CNY)": the currency is always written next to the amount so it cannot be misread. */
    private static String money(Double v, String currency, Comparison c) {
        if (v == null) return "to confirm";
        String own = String.format("%,d %s", Math.round(v), currency);
        if (currency.equals(c.baseCurrency())) return own;
        double base = v * c.valueInCny().get(currency) / c.valueInCny().get(c.baseCurrency());
        return own + String.format(" (= %,d %s)", Math.round(base), c.baseCurrency());
    }

    private static Double sum(Double a, Double b) {
        return a == null || b == null ? null : a + b;
    }
}
