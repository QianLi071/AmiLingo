package com.amilingo.platform.module.career.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.infra.ai.AiGateway;
import com.amilingo.platform.module.career.dto.request.ResumeImprovementRequest;
import com.amilingo.platform.module.career.dto.response.ResumeImprovementView;
import com.amilingo.platform.module.career.dto.response.ResumeImprovementView.Positioning;
import com.amilingo.platform.module.career.dto.response.ResumeImprovementView.Rewrite;
import com.amilingo.platform.module.career.entity.JobPosting;
import com.amilingo.platform.module.career.enums.JobRegion;
import com.amilingo.platform.module.career.enums.JobType;
import com.amilingo.platform.module.career.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResumeImprovementServiceTest {

    private static final String RESUME = """
            张三 | 13812345678 | zhangsan@example.com
            课程项目：用 Java 和 Spring Boot 开发校园二手交易平台，负责后端接口，3 人小组。
            """;

    @Mock
    private AiGateway aiGateway;

    @Mock
    private JobPostingRepository repository;

    private ResumeImprovementService service;

    @BeforeEach
    void setUp() {
        service = new ResumeImprovementService(aiGateway, repository);
    }

    @Test
    void usesFullSkillAsSystemPromptAndMasksContactDetails() {
        when(aiGateway.chatJson(anyString(), anyString(), eq(ResumeImprovementView.class)))
                .thenReturn(aiResult("负责后端接口", "主导后端接口开发，接口响应提升 30%，联系 [EMAIL_1]"));

        ResumeImprovementView view = service.improve(
                new ResumeImprovementRequest(RESUME, null, "Java 后端实习", null, "校招", null));

        ArgumentCaptor<String> system = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> user = ArgumentCaptor.forClass(String.class);
        verify(aiGateway).chatJson(system.capture(), user.capture(), eq(ResumeImprovementView.class));

        assertTrue(system.getValue().contains("# /great-resume：简历提升"));
        assertTrue(system.getValue().contains("# 主张—证据账本"));
        assertTrue(system.getValue().contains("# 商业分析经历证据工作流"));
        assertTrue(system.getValue().contains("Return exactly one JSON object"));
        assertTrue(system.getValue().contains("write the ENTIRE output in English"));

        assertFalse(user.getValue().contains("13812345678"));
        assertFalse(user.getValue().contains("zhangsan@example.com"));
        assertTrue(user.getValue().contains("[PHONE_1]"));
        assertTrue(user.getValue().contains("[EMAIL_1]"));
        assertTrue(user.getValue().contains("Java 后端实习"));

        Rewrite rewrite = view.rewrites().getFirst();
        assertTrue(rewrite.suggested().contains("zhangsan@example.com"), "placeholders are restored");
        assertEquals(List.of("30%"), rewrite.unverifiedTerms(), "numbers absent from the resume are flagged");
        assertFalse(view.disclaimer().isBlank());
    }

    @Test
    void numbersAlreadyInResumeAreNotFlagged() {
        assertTrue(ResumeImprovementService.unverifiedNumbers("带领 3 人小组完成平台", RESUME).isEmpty());
        assertEquals(List.of("5万"), ResumeImprovementService.unverifiedNumbers("服务 5万 用户", RESUME));
        assertTrue(ResumeImprovementService.unverifiedNumbers("参加过 1 次算法竞赛", "参加过一次算法比赛").isEmpty());
        assertEquals(List.of("2"), ResumeImprovementService.unverifiedNumbers("获得 2 次奖项", "参加过一次算法比赛"));
    }

    @Test
    void includesPlatformJobInPrompt() {
        JobPosting job = JobPosting.builder()
                .id(42L).companyName("示例科技").positionTitle("后端开发实习生")
                .region(JobRegion.MACAO).jobType(JobType.INTERNSHIP)
                .description("参与 Java 微服务开发").requirements("熟悉 Spring Boot")
                .officialUrl("https://example.com/jobs/42").sourceName("test").active(true)
                .build();
        when(repository.findByIdAndActiveTrue(42L)).thenReturn(Optional.of(job));
        when(aiGateway.chatJson(anyString(), anyString(), eq(ResumeImprovementView.class)))
                .thenReturn(aiResult("负责后端接口", "负责后端接口开发"));

        ResumeImprovementView view = service.improve(
                new ResumeImprovementRequest(RESUME, "42", null, null, null, null));

        ArgumentCaptor<String> user = ArgumentCaptor.forClass(String.class);
        verify(aiGateway).chatJson(anyString(), user.capture(), eq(ResumeImprovementView.class));
        assertTrue(user.getValue().contains("示例科技"));
        assertTrue(user.getValue().contains("熟悉 Spring Boot"));
        assertEquals("42", view.targetJobId());
    }

    @Test
    void rejectsUnknownJob() {
        when(repository.findByIdAndActiveTrue(7L)).thenReturn(Optional.empty());
        assertThrows(ApiException.class, () -> service.improve(
                new ResumeImprovementRequest(RESUME, "7", null, null, null, null)));
    }

    @Test
    void toleratesMissingFieldsFromModel() {
        when(aiGateway.chatJson(anyString(), anyString(), eq(ResumeImprovementView.class)))
                .thenReturn(new ResumeImprovementView(null, null, null, null, null, null, null, null, null));

        ResumeImprovementView view = service.improve(
                new ResumeImprovementRequest(RESUME, null, null, null, null, null));

        assertTrue(view.rewrites().isEmpty());
        assertTrue(view.positioning().isEmpty());
        assertEquals("", view.summary());
    }

    private ResumeImprovementView aiResult(String original, String suggested) {
        return new ResumeImprovementView(
                List.of(new Positioning("稳妥版", "Java 后端开发实习生", "")),
                "熟悉 Java 与 Spring Boot 的计算机专业学生",
                List.of(new Rewrite(original, suggested, "课程项目", "本人负责后端", "", null)),
                "您好，我是计算机专业学生……",
                "您好……",
                List.of("补充项目上线链接"),
                List.of("接口是怎么设计的？"),
                null,
                null);
    }
}
