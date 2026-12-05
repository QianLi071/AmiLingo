package com.amilingo.platform.module.career.controller;

import com.amilingo.platform.common.dto.ApiResponse;
import com.amilingo.platform.module.career.dto.response.BrowserPageInspectionView;
import com.amilingo.platform.module.career.service.BrowserPageInspectionService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 内置浏览器：打开网页前检查能否内嵌显示，并读取网页标题。 */
@RestController
@RequestMapping("/api/v1/career/browser")
public class BrowserPageInspectionController {

    private final BrowserPageInspectionService inspectionService;

    public BrowserPageInspectionController(BrowserPageInspectionService inspectionService) {
        this.inspectionService = inspectionService;
    }

    @GetMapping("/inspect")
    public ApiResponse<BrowserPageInspectionView> inspect(@RequestParam String url) {
        return ApiResponse.ok(inspectionService.inspect(url));
    }
}
