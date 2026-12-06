package com.amilingo.platform.module.career.offer.service;

import com.amilingo.platform.infra.ai.AiGateway;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.OfferDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.PayItemDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.RegionProfileDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.FxSnapshotDto;
import com.amilingo.platform.module.career.offer.engine.CompareResult.Comparison;
import com.amilingo.platform.module.career.offer.engine.OfferCompareEngine;
import com.amilingo.platform.module.career.offer.engine.OfferCompareEngineTest;
import com.amilingo.platform.module.career.offer.engine.RuleBook;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipInputStream;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doAnswer;

class OfferServicesTest {

    @Test
    void extractionKeepsOnlyAllowedValuesAndNeverMarksBlueCardApproved() {
        OfferDto raw = new OfferDto(null, " Sample Resort ", "Trainee", null, "macao", "Macao", null, "permanent", null, null, null, null,
                30, 1.5, null, null, null, null, null, Map.of(),
                List.of(new PayItemDto(null, "base", null, "monthly", 18000.0, null, null, 13.0, true, null, null, null, null, null, "MOP 18,000 x 13"),
                        new PayItemDto(null, "LOTTERY", null, "MONTHLY", 1.0, null, null, null, null, null, null, null, null, null, null),
                        new PayItemDto(null, "TIPS", null, "MONTHLY", -5.0, null, null, null, null, null, null, null, null, null, null)),
                List.of(), null,
                new RegionProfileDto(null, null, null, null, null, null, null, null, null, null, "non_resident", "BLUE_CARD", "EMPLOYER_SPONSORING", null, null),
                List.of());
        OfferExtractionService.Draft clean = OfferExtractionService.sanitize(new OfferExtractionService.Draft(raw, Map.of("company", 0.9), null, null, null));
        OfferDto o = clean.offer();
        assertEquals("Sample Resort", o.company());
        assertEquals("MACAO", o.region());
        assertEquals("MOP", o.currency(), "currency inferred from region");
        assertNull(o.probationMonths(), "30 months is outside the allowed range");
        assertNull(o.probationPayRate(), "150% is not a valid rate");
        assertEquals(2, o.payItems().size(), "unknown kinds are dropped");
        assertNull(o.payItems().get(1).guaranteedAmount(), "negative amounts are dropped");
        assertEquals("AI_EXTRACTED", o.payItems().getFirst().status());
        assertEquals("EMPLOYER_SPONSORING", o.regionProfile().workPermitStatus());
        assertEquals("UNVERIFIED", o.verificationStatus());
    }

    @Test
    void adviceFlagsNumbersThatAreNotInTheCalculation() throws Exception {
        Comparison c = comparison();
        AiGateway ai = mock(AiGateway.class);
        when(ai.chatJson(anyString(), anyString(), eq(OfferAdviceService.Advice.class))).thenReturn(new OfferAdviceService.Advice(
                "Offer A pays more.", "Your weights favour A.", List.of(new OfferAdviceService.Statement("GUESS", "A has a 98765 bonus pool")),
                List.of(), List.of(), null, null));
        OfferAdviceService service = new OfferAdviceService(ai, new ObjectMapper());
        OfferAdviceService.Advice advice = service.advise(c);
        assertTrue(advice.unverifiedNumbers().contains("98765"));
        assertEquals("OPINION", advice.statements().getFirst().kind(), "unknown labels become OPINION");
        assertTrue(service.facts(c).contains("estimatedTakeHomeAnnual"));
    }

    @Test
    void adviceRetriesMalformedAiOutputOnce() throws Exception {
        Comparison c = comparison();
        AiGateway ai = mock(AiGateway.class);
        when(ai.chatJson(anyString(), anyString(), eq(OfferAdviceService.Advice.class)))
                .thenThrow(new IllegalArgumentException("malformed JSON"))
                .thenReturn(new OfferAdviceService.Advice("Summary", "Recommendation", List.of(), List.of(), List.of(), null, null));

        OfferAdviceService.Advice result = new OfferAdviceService(ai, new ObjectMapper()).advise(c);

        assertEquals("Summary", result.summary());
        verify(ai, times(2)).chatJson(anyString(), anyString(), eq(OfferAdviceService.Advice.class));
    }

    @Test
    void excelExportContainsAllSheets() throws Exception {
        byte[] file = new OfferExcelExporter().export("A vs B", comparison());
        List<String> entries = new ArrayList<>();
        String summary = null;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(file))) {
            for (var e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) {
                entries.add(e.getName());
                if (e.getName().equals("xl/worksheets/sheet1.xml")) summary = new String(zip.readAllBytes(), StandardCharsets.UTF_8);
            }
        }
        assertTrue(entries.containsAll(List.of("[Content_Types].xml", "xl/workbook.xml", "xl/worksheets/sheet5.xml")));
        assertTrue(summary.contains("A vs B"));
        assertEquals("A", OfferExcelExporter.column(0));
        assertEquals("AA", OfferExcelExporter.column(26));
    }

    @Test
    void missingFieldsAreListedForReview() {
        OfferDto o = OfferCompareEngineTest.offer("x", "MACAO", "Macao", "MOP", List.of(), null, null);
        List<String> missing = OfferService.missingFields(o);
        assertTrue(missing.containsAll(List.of("Base salary", "Weekly hours", "Macao residency", "Work permit status")));
    }

    @Test
    void savedComparisonRecomputesFromFrozenRatesAfterNewManualRatesAreAdded() throws Exception {
        ObjectMapper json = new ObjectMapper();
        RuleBook book;
        try (InputStream in = OfferServicesTest.class.getResourceAsStream("/career/offer-rules/rules.json")) {
            book = RuleBook.fromJson(json.readTree(in));
        }
        OfferDto a = OfferCompareEngineTest.offer("a", "HONG_KONG", "Hong Kong", "HKD",
                List.of(OfferCompareEngineTest.base(30000.0, "MONTHLY", 13.0)), OfferCompareEngineTest.work(44.0, 40), OfferCompareEngineTest.hkProfile(null));
        OfferDto b = OfferCompareEngineTest.offer("b", "MAINLAND_CHINA", "Shanghai", "CNY",
                List.of(OfferCompareEngineTest.base(20000.0, "MONTHLY", 13.0)), OfferCompareEngineTest.work(40.0, 30), OfferCompareEngineTest.profile("SHANGHAI", null));
        FxSnapshotDto frozen = new FxSnapshotDto("77", "2026-12-04", Map.of("CNY", 1.0, "HKD", 0.8509, "MOP", 0.8261), "Saved official snapshot", false);

        OfferStore store = mock(OfferStore.class);
        OfferService offers = mock(OfferService.class);
        OfferRuleService rules = mock(OfferRuleService.class);
        OfferPreferenceService preferences = mock(OfferPreferenceService.class);
        when(offers.getAll(eq("workspace-a"), eq(List.of("a", "b")))).thenReturn(List.of(a, b));
        when(rules.fx("workspace-a", "77")).thenReturn(frozen);
        when(rules.ruleBook()).thenReturn(book);
        AtomicReference<com.amilingo.platform.module.career.offer.entity.OfferEntities.Comparison> persisted = new AtomicReference<>();
        doAnswer(invocation -> {
            var entity = (com.amilingo.platform.module.career.offer.entity.OfferEntities.Comparison) invocation.getArgument(0);
            entity.setId(501L);
            entity.setCreatedAt(LocalDateTime.of(2026, 12, 5, 12, 0));
            persisted.set(entity);
            return entity;
        }).when(store).save(org.mockito.ArgumentMatchers.any(com.amilingo.platform.module.career.offer.entity.OfferEntities.Comparison.class));

        OfferComparisonService service = new OfferComparisonService(store, json, offers, rules, preferences);
        OfferComparisonService.SavedComparison saved = service.run("workspace-a", new OfferComparisonService.CompareRequest(
                List.of("a", "b"), null, null, null, OfferCompareEngineTest.weights(), "77", "CNY", "TARGET", "LONG_TERM", true, false, "Frozen comparison"));
        when(store.owned(com.amilingo.platform.module.career.offer.entity.OfferEntities.Comparison.class, 501L, "workspace-a"))
                .thenReturn(java.util.Optional.of(persisted.get()));
        when(rules.fx("workspace-a", "77")).thenReturn(new FxSnapshotDto("88", "2026-12-05",
                Map.of("CNY", 1.0, "HKD", 0.5, "MOP", 0.5), "New manual rates", true));

        OfferComparisonService.RecomputeResult recomputed = service.recompute("workspace-a", saved.id());

        assertTrue(recomputed.identical());
        assertEquals("Saved official snapshot", recomputed.recomputed().fxSource());
        assertEquals(saved.result(), recomputed.recomputed());
    }

    private static Comparison comparison() throws Exception {
        RuleBook rules;
        try (InputStream in = OfferServicesTest.class.getResourceAsStream("/career/offer-rules/rules.json")) {
            rules = RuleBook.fromJson(new ObjectMapper().readTree(in));
        }
        OfferDto a = OfferCompareEngineTest.offer("a", "HONG_KONG", "Hong Kong", "HKD", List.of(OfferCompareEngineTest.base(30000.0, "MONTHLY", 13.0)),
                OfferCompareEngineTest.work(44.0, 40), OfferCompareEngineTest.hkProfile(null));
        OfferDto b = OfferCompareEngineTest.offer("b", "MAINLAND_CHINA", "Shanghai", "CNY", List.of(OfferCompareEngineTest.base(20000.0, "MONTHLY", 13.0)),
                OfferCompareEngineTest.work(40.0, 30), OfferCompareEngineTest.profile("SHANGHAI", null));
        return new OfferCompareEngine().compare(List.of(a, b), null, OfferCompareEngineTest.weights(), OfferCompareEngineTest.FX, rules,
                LocalDate.of(2026, 12, 5), new OfferCompareEngine.Options("CNY", "TARGET", "LONG_TERM", true, false));
    }
}
