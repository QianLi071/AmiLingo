package com.amilingo.platform.module.career.offer.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.OfferDto;
import com.amilingo.platform.module.career.offer.engine.OfferCompareEngineTest;
import com.amilingo.platform.module.career.offer.entity.OfferEntities;
import com.amilingo.platform.module.career.repository.JobPostingRepository;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OfferServiceCrudTest {

    @Test
    void createUpdateDeleteAndWorkspaceIsolation() {
        OfferStore store = mock(OfferStore.class);
        when(store.byWorkspace(OfferEntities.Offer.class, "workspace-a")).thenReturn(List.of());
        when(store.byOffer(any(), anyLong())).thenReturn(List.of());
        doAnswer(invocation -> {
            Object value = invocation.getArgument(0);
            if (value instanceof OfferEntities.Base base && base.getId() == null) base.setId(101L);
            return value;
        }).when(store).save(any());

        OfferService service = new OfferService(store, new ObjectMapper(), mock(JobPostingRepository.class));
        OfferDto input = OfferCompareEngineTest.offer(null, "HONG_KONG", "Hong Kong", "HKD", List.of(), null, null);
        OfferDto created = service.create("workspace-a", input);

        assertEquals("101", created.id());
        assertEquals("Company null", created.company());

        OfferEntities.Offer entity = new OfferEntities.Offer();
        entity.setId(101L);
        entity.setWorkspaceId("workspace-a");
        entity.setCompany(created.company());
        entity.setTitle(created.title());
        entity.setIndustry(created.industry());
        entity.setRegion(created.region());
        entity.setCity(created.city());
        entity.setCurrency(created.currency());
        entity.setContractType(created.contractType());
        entity.setSource(created.source());
        entity.setVerificationStatus(created.verificationStatus());
        entity.setRatingsJson("{}");
        entity.setMissingJson("[]");
        when(store.owned(OfferEntities.Offer.class, 101L, "workspace-a")).thenReturn(Optional.of(entity));
        when(store.owned(OfferEntities.Offer.class, 101L, "workspace-b")).thenReturn(Optional.empty());

        OfferDto update = new OfferDto(created.id(), "Updated Company", created.title(), created.industry(), created.region(), created.city(),
                created.currency(), created.contractType(), created.source(), created.sourceRef(), created.verificationStatus(), created.aiConfidence(),
                created.probationMonths(), created.probationPayRate(), created.noticeMonths(), created.nonCompeteMonths(), created.nonCompetePaid(),
                created.terminationNotes(), created.notes(), created.ratings(), created.payItems(), created.benefits(), created.work(), created.regionProfile(), created.missingFields());
        assertEquals("Updated Company", service.update("workspace-a", "101", update).company());
        assertThrows(ApiException.class, () -> service.get("workspace-b", "101"));

        service.delete("workspace-a", "101");
        verify(store).remove(eq(entity));
    }
}
