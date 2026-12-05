package com.amilingo.platform.module.career.offer.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.FxSnapshotDto;
import com.amilingo.platform.module.career.offer.entity.OfferEntities;
import com.amilingo.platform.module.career.offer.engine.RuleBook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Versioned tax rules and exchange-rate snapshots. rules.json is imported into the database on startup:
 * new codes are inserted; an existing code is never overwritten, so published versions stay reproducible.
 */
@Service
public class OfferRuleService implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(OfferRuleService.class);

    private final OfferStore store;
    private final ObjectMapper json;

    public OfferRuleService(OfferStore store, ObjectMapper json) {
        this.store = store;
        this.json = json;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        try (InputStream in = new ClassPathResource("career/offer-rules/rules.json").getInputStream()) {
            JsonNode root = json.readTree(in);
            int added = 0;
            for (JsonNode v : root.path("versions")) {
                String code = v.path("code").asString();
                if (store.ruleByCode(code).isPresent()) {
                    continue;
                }
                RuleBook.RuleVersion parsed = RuleBook.fromNode(v);
                OfferEntities.RuleVersion e = new OfferEntities.RuleVersion();
                e.setCode(code);
                e.setName(v.path("name").asString());
                e.setRegion(parsed.region());
                e.setKind(parsed.kind());
                e.setCity(parsed.city());
                e.setEffectiveFrom(parsed.effectiveFrom());
                e.setEffectiveTo(parsed.effectiveTo());
                e.setParamsJson(json.writeValueAsString(v.path("params")));
                e.setToVerifyJson(json.writeValueAsString(parsed.toVerify()));
                store.save(e);
                for (JsonNode s : v.path("sources")) {
                    OfferEntities.RuleSource src = new OfferEntities.RuleSource();
                    src.setRuleCode(code);
                    src.setTitle(s.path("title").asString());
                    src.setPublisher(s.path("publisher").asString());
                    src.setUrl(s.path("url").asString());
                    src.setPublished(s.path("published").asString());
                    store.save(src);
                }
                added++;
            }
            for (JsonNode f : root.path("fxSnapshots")) {
                String code = f.path("code").asString();
                boolean exists = store.all(OfferEntities.FxSnapshot.class).stream().anyMatch(x -> code.equals(x.getCode()));
                if (exists) continue;
                OfferEntities.FxSnapshot fx = new OfferEntities.FxSnapshot();
                fx.setCode(code);
                fx.setAsOf(LocalDate.parse(f.path("asOf").asString()));
                fx.setRatesJson(json.writeValueAsString(f.path("valueInCny")));
                fx.setSource(f.path("source").asString());
                fx.setManual(false);
                store.save(fx);
            }
            log.info("Offer compare rules: {} new rule version(s) imported", added);
        }
    }

    @Transactional(readOnly = true)
    public RuleBook ruleBook() {
        List<RuleBook.RuleVersion> versions = new ArrayList<>();
        for (OfferEntities.RuleVersion e : store.all(OfferEntities.RuleVersion.class)) {
            versions.add(new RuleBook.RuleVersion(e.getCode(), e.getRegion(), e.getKind(), e.getCity(), e.getEffectiveFrom(),
                    e.getEffectiveTo(), json.readTree(e.getParamsJson()),
                    json.readValue(e.getToVerifyJson(), new TypeReference<List<String>>() {})));
        }
        return new RuleBook(List.copyOf(versions));
    }

    public record RuleView(String code, String name, String region, String kind, String city, String effectiveFrom, String effectiveTo,
                           JsonNode params, List<String> toVerify, List<SourceView> sources) {
    }

    public record SourceView(String title, String publisher, String url, String published) {
    }

    @Transactional(readOnly = true)
    public List<RuleView> listRules() {
        return store.all(OfferEntities.RuleVersion.class).stream()
                .sorted((a, b) -> a.getRegion().equals(b.getRegion()) ? b.getEffectiveFrom().compareTo(a.getEffectiveFrom()) : a.getRegion().compareTo(b.getRegion()))
                .map(e -> new RuleView(e.getCode(), e.getName(), e.getRegion(), e.getKind(), e.getCity(), String.valueOf(e.getEffectiveFrom()),
                        e.getEffectiveTo() == null ? null : e.getEffectiveTo().toString(), json.readTree(e.getParamsJson()),
                        json.readValue(e.getToVerifyJson(), new TypeReference<List<String>>() {}),
                        store.sourcesFor(e.getCode()).stream().map(s -> new SourceView(s.getTitle(), s.getPublisher(), s.getUrl(), s.getPublished())).toList()))
                .toList();
    }

    // ---------------------------------------------------------------- FX

    @Transactional(readOnly = true)
    public List<FxSnapshotDto> fxList(String ws) {
        return store.fxVisibleTo(ws).stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public FxSnapshotDto fx(String ws, String id) {
        if (id == null || id.isBlank()) {
            return fxList(ws).stream().findFirst().orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "No exchange rates available."));
        }
        OfferEntities.FxSnapshot f = store.find(OfferEntities.FxSnapshot.class, OfferService.parse(id))
                .filter(x -> x.getWorkspaceId() == null || ws.equals(x.getWorkspaceId()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Exchange-rate snapshot not found."));
        return toDto(f);
    }

    /** Saves user-entered rates as a new manual snapshot; existing snapshots are never changed. */
    @Transactional
    public FxSnapshotDto saveManual(String ws, FxSnapshotDto dto) {
        Map<String, Double> rates = dto.valueInCny();
        if (rates == null) throw new ApiException(HttpStatus.BAD_REQUEST, "Enter the exchange rates.");
        Map<String, Double> clean = new LinkedHashMap<>();
        clean.put("CNY", 1.0);
        for (String c : List.of("HKD", "MOP")) {
            Double r = rates.get(c);
            if (r == null || r <= 0 || r > 10) throw new ApiException(HttpStatus.BAD_REQUEST, "Enter a valid CNY value for 1 " + c + ".");
            clean.put(c, r);
        }
        OfferEntities.FxSnapshot f = new OfferEntities.FxSnapshot();
        f.setWorkspaceId(ws);
        f.setCode("FX-MANUAL-" + LocalDate.now());
        f.setAsOf(dto.asOf() == null || dto.asOf().isBlank() ? LocalDate.now() : LocalDate.parse(dto.asOf()));
        f.setRatesJson(json.writeValueAsString(clean));
        f.setSource(dto.source() == null || dto.source().isBlank() ? "Entered by you" : dto.source().trim());
        f.setManual(true);
        store.save(f);
        return toDto(f);
    }

    FxSnapshotDto toDto(OfferEntities.FxSnapshot f) {
        return new FxSnapshotDto(String.valueOf(f.getId()), f.getAsOf().toString(),
                json.readValue(f.getRatesJson(), new TypeReference<Map<String, Double>>() {}), f.getSource(), f.isManual());
    }
}
