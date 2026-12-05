package com.amilingo.platform.module.career.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/**
 * 按 great-resume skill 的默认输出顺序组织的结果：
 * 岗位定位、简历摘要、经历改写、HR 开场白、证据补强清单与可能追问。
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ResumeImprovementView(
        List<Positioning> positioning,
        String summary,
        List<Rewrite> rewrites,
        String hrIntroShort,
        String hrIntroFull,
        List<String> evidenceGaps,
        List<String> likelyQuestions,
        String targetJobId,
        String disclaimer
) {

    /** 岗位定位：稳妥版或进取版；进取版需说明待补证据。 */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Positioning(
            String variant,
            String statement,
            String evidenceNeeded
    ) {
    }

    /**
     * 强主张审计：原始说法—建议写法—事实证据—个人边界—风险/待确认。
     * unverifiedTerms 由服务端计算：建议写法中出现、但原简历没有的数字，需要学生核实。
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Rewrite(
            String original,
            String suggested,
            String evidence,
            String personalBoundary,
            String riskOrToConfirm,
            List<String> unverifiedTerms
    ) {
    }
}
