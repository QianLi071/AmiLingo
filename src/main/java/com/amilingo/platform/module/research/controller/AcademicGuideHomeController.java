package com.amilingo.platform.module.research.controller;

import com.amilingo.platform.common.dto.Result;
import com.amilingo.platform.module.paper.service.AcademicSecurity;
import com.amilingo.platform.module.research.service.AcademicGuideHomeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController @RequestMapping("/api/research/guidance") @RequiredArgsConstructor
public class AcademicGuideHomeController {
    private final AcademicGuideHomeService home;
    private final AcademicSecurity security;
    @GetMapping("/home") public Result<AcademicGuideHomeService.Home> home() {
        return Result.ok(home.home(security.currentUser()));
    }
}
