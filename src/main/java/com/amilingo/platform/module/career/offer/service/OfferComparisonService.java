package com.amilingo.platform.module.career.offer.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.CostDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.FxSnapshotDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.OfferDto;
import com.amilingo.platform.module.career.offer.engine.CompareResult.Comparison;
import com.amilingo.platform.module.career.offer.engine.OfferCompareEngine;
import com.amilingo.platform.module.career.offer.engine.RuleBook;
import com.amilingo.platform.module.career.offer.entity.OfferEntities;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Runs and stores comparisons. Each saved comparison keeps a full snapshot of its inputs, the exchange rates and the
 * rule versions it used, so it can be recomputed exactly and is never changed by later rate or rule updates.
 */
@Service
public class OfferComparisonService {

    public record CompareRequest(
            @NotNull(message = "Choose the offers to compare.") @Size(min = 2, max = 5, message = "Choose 2 to 5 offers to compare.") List<String> offerIds,
            String scenarioId,
            Map<String, CostDto> costs,
            String weightProfileId,
            Map<String, Integer> weights,
            String fxSnapshotId,
            @Pattern(regexp = "CNY|HKD|MOP", message = "Base currency must be CNY, HKD or MOP.") String baseCurrency,
            @Pattern(regexp = "GUARANTEED|TARGET|MAX", message = "Score basis is invalid.") String scoreBasis,
            @Pattern(regexp = "FIRST_YEAR|LONG_TERM", message = "Score period is invalid.") String scorePeriod,
            Boolean afterTax,
            Boolean includeEquity,
            @Size(max = 200, message = "Title must be at most 200 characters.") String title
    ) {
    }

    /** Everything needed to recompute a comparison without the live database state. */
    record Snapshot(List<OfferDto> offers, Map<String, CostDto> costs, Map<String, Integer> weights, FxSnapshotDto fx,
                    OfferCompareEngine.Options options, String asOf) {
    }

    public record SavedComparison(String id, String title, String createdAt, String scenarioId, String weightProfileId,
                                  Comparison result, Object advice) {
    }

    public record RecomputeResult(SavedComparison saved, Comparison recomputed, boolean identical) {
    }

    private final OfferStore store;
    private final ObjectMapper json;
    private final OfferService offers;
    private final OfferRuleService rules;
    private final OfferPreferenceService preferences;
    private final OfferCompareEngine engine = new OfferCompareEngine();

    public OfferComparisonService(OfferStore store, ObjectMapper json, OfferService offers, OfferRuleService rules,
                                  OfferPreferenceService preferences) {
        this.store = store;
        this.json = json;
        this.offers = offers;
        this.rules = rules;
        this.preferences = preferences;
    }

    @Transactional
    public SavedComparison run(String ws, CompareRequest req) {
        List<OfferDto> selected = offers.getAll(ws, req.offerIds().stream().distinct().toList());
        Map<String, CostDto> costs = req.costs();
        if (costs == null && req.scenarioId() != null && !req.scenarioId().isBlank()) {
            costs = preferences.scenario(ws, req.scenarioId()).costs();
        }
        Map<String, Integer> weights = req.weights();
        if (weights == null && req.weightProfileId() != null) {
            weights = preferences.weightProfiles(ws).stream().filter(w -> w.id().equals(req.weightProfileId())).findFirst()
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Weight profile not found.")).weights();
        }
        FxSnapshotDto fx = rules.fx(ws, req.fxSnapshotId());
        OfferCompareEngine.Options options = new OfferCompareEngine.Options(
                req.baseCurrency() == null ? "CNY" : req.baseCurrency(),
                req.scoreBasis() == null ? "TARGET" : req.scoreBasis(),
                req.scorePeriod() == null ? "LONG_TERM" : req.scorePeriod(),
                !Boolean.FALSE.equals(req.afterTax()), Boolean.TRUE.equals(req.includeEquity()));
        LocalDate asOf = LocalDate.now();
        Comparison result = compute(selected, costs, weights, fx, rules.ruleBook(), asOf, options);

        OfferEntities.Comparison c = new OfferEntities.Comparison();
        c.setWorkspaceId(ws);
        c.setTitle(req.title() == null || req.title().isBlank()
                ? String.join(" vs ", selected.stream().map(OfferDto::company).toList()) : req.title().trim());
        c.setAsOf(asOf);
        c.setFxSnapshotId(fx.id() == null ? null : OfferService.parse(fx.id()));
        c.setScenarioId(req.scenarioId() == null || req.scenarioId().isBlank() ? null : OfferService.parse(req.scenarioId()));
        c.setWeightProfileId(req.weightProfileId() == null || req.weightProfileId().isBlank() ? null : OfferService.parse(req.weightProfileId()));
        c.setRuleCodes(String.join(",", result.ruleCodes()));
        c.setInputJson(json.writeValueAsString(new Snapshot(selected, costs, weights, fx, options, asOf.toString())));
        c.setResultJson(json.writeValueAsString(result));
        store.save(c);
        return toSaved(c);
    }

    @Transactional(readOnly = true)
    public List<SavedComparison> list(String ws) {
        return store.byWorkspace(OfferEntities.Comparison.class, ws).stream().map(this::toSaved).toList();
    }

    @Transactional(readOnly = true)
    public SavedComparison get(String ws, String id) {
        return toSaved(owned(ws, id));
    }

    /** Recomputes from the stored snapshot with the stored rule versions and rates, and checks it matches. */
    @Transactional(readOnly = true)
    public RecomputeResult recompute(String ws, String id) {
        OfferEntities.Comparison c = owned(ws, id);
        Snapshot s = json.readValue(c.getInputJson(), Snapshot.class);
        List<String> codes = List.of(c.getRuleCodes().split(","));
        Comparison again = compute(s.offers(), s.costs(), s.weights(), s.fx(), rules.ruleBook().only(codes), LocalDate.parse(s.asOf()), s.options());
        SavedComparison saved = toSaved(c);
        boolean same = json.writeValueAsString(again).equals(json.writeValueAsString(saved.result()));
        return new RecomputeResult(saved, again, same);
    }

    @Transactional
    public void delete(String ws, String id) {
        store.remove(owned(ws, id));
    }

    @Transactional
    public void saveAdvice(String ws, String id, Object advice) {
        OfferEntities.Comparison c = owned(ws, id);
        c.setAdviceJson(json.writeValueAsString(advice));
        store.merge(c);
    }

    Comparison compute(List<OfferDto> selected, Map<String, CostDto> costs, Map<String, Integer> weights, FxSnapshotDto fx,
                       RuleBook book, LocalDate asOf, OfferCompareEngine.Options options) {
        try {
            return engine.compare(selected, costs, weights, fx, book, asOf, options);
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    private OfferEntities.Comparison owned(String ws, String id) {
        return store.owned(OfferEntities.Comparison.class, OfferService.parse(id), ws)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Comparison not found."));
    }

    private SavedComparison toSaved(OfferEntities.Comparison c) {
        Object advice = c.getAdviceJson() == null ? null : json.readValue(c.getAdviceJson(), new TypeReference<Map<String, Object>>() {});
        return new SavedComparison(String.valueOf(c.getId()), c.getTitle(), String.valueOf(c.getCreatedAt()),
                c.getScenarioId() == null ? null : String.valueOf(c.getScenarioId()),
                c.getWeightProfileId() == null ? null : String.valueOf(c.getWeightProfileId()),
                json.readValue(c.getResultJson(), Comparison.class), advice);
    }
}
