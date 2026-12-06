package com.amilingo.platform.module.career.bootstrap;

import com.amilingo.platform.module.career.entity.JobPosting;
import com.amilingo.platform.module.career.enums.InternshipKind;
import com.amilingo.platform.module.career.enums.JobRegion;
import com.amilingo.platform.module.career.enums.JobType;
import com.amilingo.platform.module.career.repository.JobPostingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobPostingSeedLoaderTest {

    @Mock
    private JobPostingRepository repository;

    @Test
    void importsNewPostingAndRefreshesExistingOfficialUrl() throws Exception {
        JobPosting existing = JobPosting.builder()
                .id(10L)
                .companyName("Old company name")
                .positionTitle("Old title")
                .officialUrl("https://example.com/jobs/2")
                .build();
        when(repository.findByOfficialUrl(anyString()))
                .thenReturn(Optional.empty(), Optional.of(existing));
        JobPostingSeedLoader loader = new JobPostingSeedLoader(repository, new ObjectMapper());

        int imported = loader.importFrom(new ByteArrayInputStream(json().getBytes(StandardCharsets.UTF_8)));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<JobPosting>> captor = ArgumentCaptor.forClass(List.class);
        verify(repository).saveAll(captor.capture());
        List<JobPosting> saved = captor.getValue();
        assertEquals(2, imported);
        assertEquals("Software Engineering Intern", saved.getFirst().getPositionTitle());
        assertEquals(JobRegion.HONG_KONG, saved.getFirst().getRegion());
        assertEquals(JobType.INTERNSHIP, saved.getFirst().getJobType());
        assertEquals("example", saved.getFirst().getSourceKey());
        assertEquals(10L, saved.get(1).getId());
        assertEquals("Graduate Engineer", saved.get(1).getPositionTitle());
        assertEquals(JobRegion.MACAO, saved.get(1).getRegion());
    }

    @Test
    void deactivatesPostingRemovedFromTheSameSourceOnly() throws Exception {
        JobPosting removed = JobPosting.builder().officialUrl("https://example.com/jobs/old").sourceKey("example").active(true).build();
        JobPosting otherSource = JobPosting.builder().officialUrl("https://other.example/jobs/1").sourceKey("other").active(true).build();
        when(repository.findByOfficialUrl(anyString())).thenReturn(Optional.empty());
        when(repository.findAllBySourceKey("example")).thenReturn(List.of(removed));

        new JobPostingSeedLoader(repository, new ObjectMapper()).importFrom(
                new ByteArrayInputStream(json().getBytes(StandardCharsets.UTF_8)));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<JobPosting>> captor = ArgumentCaptor.forClass(List.class);
        verify(repository, times(2)).saveAll(captor.capture());
        assertEquals(List.of(removed), captor.getAllValues().get(1));
        assertEquals(false, removed.isActive());
        assertEquals(true, otherSource.isActive());
    }

    @Test
    void readsInternshipKindAndRecruitBatchWhenPresent() throws Exception {
        when(repository.findByOfficialUrl(anyString())).thenReturn(Optional.empty());
        String json = """
                {"postings": [{
                  "companyName": "Example Bank", "positionTitle": "Analyst Intern", "region": "MAINLAND_CHINA",
                  "jobType": "INTERNSHIP", "internshipKind": "SUMMER", "recruitBatch": "Summer internship",
                  "description": "Summer programme", "officialUrl": "https://example.com/jobs/3",
                  "sourceKey": "example", "sourceName": "Spreadsheet", "active": true}]}
                """;

        new JobPostingSeedLoader(repository, new ObjectMapper()).importFrom(
                new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<JobPosting>> captor = ArgumentCaptor.forClass(List.class);
        verify(repository).saveAll(captor.capture());
        JobPosting saved = captor.getValue().getFirst();
        assertEquals(InternshipKind.SUMMER, saved.getInternshipKind());
        assertEquals("Summer internship", saved.getRecruitBatch());
    }

    private String json() {
        return """
                {
                  "postings": [
                    {
                      "companyName": "Example One",
                      "positionTitle": "Software Engineering Intern",
                      "region": "HONG_KONG",
                      "jobType": "INTERNSHIP",
                      "industry": "Technology",
                      "location": "Hong Kong",
                      "description": "Build software",
                      "requirements": "Students",
                      "applicationDeadline": null,
                      "officialUrl": "https://example.com/jobs/1",
                      "sourceKey": "example",
                      "sourceName": "Official careers site",
                      "active": true
                    },
                    {
                      "companyName": "Example Two",
                      "positionTitle": "Graduate Engineer",
                      "region": "MACAO",
                      "jobType": "GRADUATE_PROGRAM",
                      "description": "Build systems",
                      "officialUrl": "https://example.com/jobs/2",
                      "sourceKey": "example",
                      "sourceName": "Official careers site",
                      "active": true
                    }
                  ]
                }
                """;
    }
}
