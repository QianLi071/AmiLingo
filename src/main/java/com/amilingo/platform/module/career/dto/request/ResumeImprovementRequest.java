package com.amilingo.platform.module.career.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * AI 简历提升请求。简历只用于本次生成，服务器不保存。
 *
 * @param resumeText           学生粘贴的简历或经历文本
 * @param targetJobId          可选：平台内岗位 ID（字符串形式的雪花 ID）
 * @param targetRole           可选：目标岗位名称
 * @param targetJobDescription 可选：目标岗位 JD
 * @param channel              可选：求职渠道，例如校招、Boss 直聘、企业官网
 * @param focus                可选：希望突出的方向
 */
public record ResumeImprovementRequest(
        @NotBlank(message = "Resume is required.") @Size(max = 12000, message = "Resume must be at most 12000 characters.") String resumeText,
        @Pattern(regexp = "\\d{1,19}", message = "Job ID is invalid.") String targetJobId,
        @Size(max = 128, message = "Target role must be at most 128 characters.") String targetRole,
        @Size(max = 10000, message = "Job description must be at most 10000 characters.") String targetJobDescription,
        @Size(max = 64, message = "Channel must be at most 64 characters.") String channel,
        @Size(max = 500, message = "Focus must be at most 500 characters.") String focus
) {
}
