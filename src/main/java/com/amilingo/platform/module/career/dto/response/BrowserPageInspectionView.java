package com.amilingo.platform.module.career.dto.response;

/**
 * 内置浏览器打开网页前的检查结果。
 *
 * @param url        用户请求的网址
 * @param finalUrl   跟随重定向后的网址
 * @param reachable  是否成功访问
 * @param embeddable 是否允许在 iframe 中显示（未被 X-Frame-Options / CSP frame-ancestors 禁止）
 * @param title      网页标题，读取不到时为 null
 * @param reason     不可嵌入或不可访问的原因，面向用户展示
 */
public record BrowserPageInspectionView(
        String url,
        String finalUrl,
        boolean reachable,
        boolean embeddable,
        String title,
        String reason
) {
}
