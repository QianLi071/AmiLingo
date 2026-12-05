package com.amilingo.platform.module.career.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.career.dto.response.ScreeningExtractionView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ScreeningImageServiceTest {

    private static final String IMAGE = "data:image/png;base64,iVBORw0KGgo=";

    @Mock
    private CareerVisionClient visionClient;

    private ScreeningImageService service;

    @BeforeEach
    void setUp() {
        service = new ScreeningImageService(visionClient, new ObjectMapper());
    }

    @Test
    void readsRegistryScreenshotIntoFormFields() {
        when(visionClient.readImages(anyString(), anyString(), eq(List.of(IMAGE)))).thenReturn("""
                {"companyName":"XX科技有限公司","region":"mainland_china","registeredCapitalCny":10000000,"paidInCapitalCny":500000,
                 "insuredEmployees":4,"lawsuitCount":23,"businessAbnormality":true,"foundedDate":"2022-03-15",
                 "images":[{"index":1,"kind":"registry","readable":true,"note":"Tianyancha page"},{"index":9,"kind":"bogus"}]}
                """);

        ScreeningExtractionView view = service.read(List.of(IMAGE));

        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(visionClient).readImages(prompt.capture(), anyString(), eq(List.of(IMAGE)));
        assertTrue(prompt.getValue().contains("Never guess"));
        assertEquals("XX科技有限公司", view.companyName());
        assertEquals("MAINLAND_CHINA", view.region());
        assertEquals(new BigDecimal("500000"), view.paidInCapitalCny());
        assertEquals(23, view.lawsuitCount());
        assertEquals(1, view.images().size(), "notes for images that were not sent are dropped");
    }

    @Test
    void dropsImpossibleValues() {
        ScreeningExtractionView raw = new ScreeningExtractionView("  ", "MARS", -5, null, null, null, null,
                new BigDecimal("-1"), null, -2, "2999-01-01", null, null, null, null, null, null, null, null, null, null, null, null);
        ScreeningExtractionView clean = ScreeningImageService.sanitize(raw, 1);
        assertNull(clean.companyName());
        assertNull(clean.region());
        assertNull(clean.headcount());
        assertNull(clean.registeredCapitalCny());
        assertNull(clean.foundedDate(), "future dates are rejected");
        assertTrue(ScreeningImageService.isEmpty(clean));
    }

    @Test
    void unreadableScreenshotsAskForManualEntry() {
        when(visionClient.readImages(anyString(), anyString(), eq(List.of(IMAGE))))
                .thenReturn("{\"images\":[{\"index\":1,\"kind\":\"other\",\"readable\":false,\"note\":\"blurry\"}]}");
        ApiException error = assertThrows(ApiException.class, () -> service.read(List.of(IMAGE)));
        assertTrue(error.getMessage().contains("type the details"));
    }
}
