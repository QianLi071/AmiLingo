package com.amilingo.platform.module.career.offer.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.CostDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.ScenarioDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.WeightProfileDto;
import com.amilingo.platform.module.career.offer.engine.OfferCompareEngine;
import com.amilingo.platform.module.career.offer.entity.OfferEntities;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

/** Saved living-cost scenarios and priority weight profiles. */
@Service
public class OfferPreferenceService {

    private static final int MAX_SAVED = 20;
    private final OfferStore store;
    private final ObjectMapper json;

    public OfferPreferenceService(OfferStore store, ObjectMapper json) {
        this.store = store;
        this.json = json;
    }

    @Transactional(readOnly = true)
    public List<ScenarioDto> scenarios(String ws) {
        return store.byWorkspace(OfferEntities.Scenario.class, ws).stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public ScenarioDto scenario(String ws, String id) {
        return toDto(ownedScenario(ws, id));
    }

    @Transactional
    public ScenarioDto saveScenario(String ws, String id, ScenarioDto dto) {
        OfferEntities.Scenario s = id == null ? new OfferEntities.Scenario() : ownedScenario(ws, id);
        if (id == null && store.byWorkspace(OfferEntities.Scenario.class, ws).size() >= MAX_SAVED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You can save up to " + MAX_SAVED + " scenarios.");
        }
        s.setWorkspaceId(ws);
        s.setName(dto.name().trim());
        s.setBaseCurrency(dto.baseCurrency() == null ? "CNY" : dto.baseCurrency());
        s.setCostsJson(json.writeValueAsString(dto.costs() == null ? Map.of() : dto.costs()));
        if (id == null) store.save(s); else store.merge(s);
        return toDto(s);
    }

    @Transactional
    public void deleteScenario(String ws, String id) {
        store.remove(ownedScenario(ws, id));
    }

    @Transactional(readOnly = true)
    public List<WeightProfileDto> weightProfiles(String ws) {
        return store.byWorkspace(OfferEntities.WeightProfile.class, ws).stream().map(this::toDto).toList();
    }

    @Transactional
    public WeightProfileDto saveWeights(String ws, String id, WeightProfileDto dto) {
        try {
            OfferCompareEngine.validateWeights(dto.weights());
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
        OfferEntities.WeightProfile w = id == null ? new OfferEntities.WeightProfile()
                : store.owned(OfferEntities.WeightProfile.class, OfferService.parse(id), ws)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Weight profile not found."));
        if (id == null && store.byWorkspace(OfferEntities.WeightProfile.class, ws).size() >= MAX_SAVED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You can save up to " + MAX_SAVED + " weight profiles.");
        }
        w.setWorkspaceId(ws);
        w.setName(dto.name().trim());
        w.setWeightsJson(json.writeValueAsString(dto.weights()));
        if (id == null) store.save(w); else store.merge(w);
        return toDto(w);
    }

    @Transactional
    public void deleteWeights(String ws, String id) {
        store.remove(store.owned(OfferEntities.WeightProfile.class, OfferService.parse(id), ws)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Weight profile not found.")));
    }

    private OfferEntities.Scenario ownedScenario(String ws, String id) {
        return store.owned(OfferEntities.Scenario.class, OfferService.parse(id), ws)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Scenario not found."));
    }

    private ScenarioDto toDto(OfferEntities.Scenario s) {
        return new ScenarioDto(String.valueOf(s.getId()), s.getName(), s.getBaseCurrency(),
                json.readValue(s.getCostsJson(), new TypeReference<Map<String, CostDto>>() {}));
    }

    private WeightProfileDto toDto(OfferEntities.WeightProfile w) {
        return new WeightProfileDto(String.valueOf(w.getId()), w.getName(),
                json.readValue(w.getWeightsJson(), new TypeReference<Map<String, Integer>>() {}));
    }
}
