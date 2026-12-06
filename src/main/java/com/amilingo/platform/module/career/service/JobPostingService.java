package com.amilingo.platform.module.career.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.career.dto.response.JobPostingView;
import com.amilingo.platform.module.career.entity.JobPosting;
import com.amilingo.platform.module.career.enums.InternshipKind;
import com.amilingo.platform.module.career.enums.JobRegion;
import com.amilingo.platform.module.career.enums.JobType;
import com.amilingo.platform.module.career.repository.JobPostingRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class JobPostingService {

    private static final Map<String, String> SEARCH_ALIASES = Map.ofEntries(
            Map.entry("计算机", "computer"),
            Map.entry("计算机科学", "computer science"),
            Map.entry("软件工程", "software engineering"),
            Map.entry("人工智能", "artificial intelligence"),
            Map.entry("数据科学", "data science"),
            Map.entry("统计学", "statistics"),
            Map.entry("金融", "finance"),
            Map.entry("金融工程", "financial engineering"),
            Map.entry("经济学", "economics"),
            Map.entry("会计", "accounting"),
            Map.entry("市场营销", "marketing"),
            Map.entry("法学", "law"),
            Map.entry("人力资源", "human resources"),
            Map.entry("机械工程", "mechanical engineering"),
            Map.entry("电子工程", "electronic engineering"),
            Map.entry("生物医学", "biomedical"),
            Map.entry("公共卫生", "public health"),
            Map.entry("新闻传播", "journalism and communication"),
            Map.entry("设计", "design")
    );

    private final JobPostingRepository jobPostingRepository;

    public JobPostingService(JobPostingRepository jobPostingRepository) {
        this.jobPostingRepository = jobPostingRepository;
    }

    @Transactional(readOnly = true)
    public List<JobPostingView> list(JobRegion region, JobType jobType, InternshipKind internshipKind,
                                     String recruitBatch, String sourceKey, String keyword) {
        String normalizedKeyword = normalizeKeyword(keyword);
        String normalizedRecruitBatch = normalizeText(recruitBatch);
        String normalizedSourceKey = normalizeText(sourceKey);
        // An internship type only makes sense for internships, so it implies that job type.
        JobType effectiveType = internshipKind != null && jobType == null ? JobType.INTERNSHIP : jobType;
        return jobPostingRepository.searchActive(region, effectiveType, internshipKind, normalizedRecruitBatch,
                        normalizedSourceKey, normalizedKeyword)
                .stream()
                .map(JobPostingView::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public JobPostingView get(Long id) {
        JobPosting job = jobPostingRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "The opportunity does not exist or is no longer active."));
        return JobPostingView.from(job);
    }

    private String normalizeKeyword(String keyword) {
        String normalized = normalizeText(keyword);
        if (normalized == null) {
            return null;
        }
        return SEARCH_ALIASES.getOrDefault(normalized.toLowerCase(), normalized);
    }

    private String normalizeText(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
