package com.amilingo.platform.module.career.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.career.dto.response.JobDescriptionExtractionView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobDescriptionImageServiceTest {

    @Mock CareerVisionClient visionClient;
    private JobDescriptionImageService service;

    @BeforeEach
    void setUp() {
        service = new JobDescriptionImageService(visionClient, new ObjectMapper());
    }

    @Test
    void extractsACompactEnglishJobDescription() {
        List<String> images = List.of("data:image/png;base64,AAAA");
        when(visionClient.readImages(anyString(), anyString(), eq(images), eq(1400)))
                .thenReturn("{\"companyName\":\"Example\",\"jobTitle\":\"Software Intern\",\"jobDescription\":\"Build React features.\"}");

        JobDescriptionExtractionView result = service.read(images);

        assertEquals("Software Intern", result.jobTitle());
        assertEquals("Build React features.", result.jobDescription());
    }

    @Test
    void rejectsImagesWithoutAJobDescription() {
        List<String> images = List.of("data:image/png;base64,AAAA");
        when(visionClient.readImages(anyString(), anyString(), eq(images), eq(1400)))
                .thenReturn("{\"companyName\":\"Example\",\"jobTitle\":\"Software Intern\",\"jobDescription\":\"\"}");

        assertThrows(ApiException.class, () -> service.read(images));
    }
}
