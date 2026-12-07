package com.amilingo.platform.module.research.controller;

import com.amilingo.platform.common.dto.Result;
import com.amilingo.platform.module.paper.service.AcademicSecurity;
import com.amilingo.platform.module.research.service.AcademicAssistantService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/research/assistant") @RequiredArgsConstructor
public class AcademicAssistantController {
    private final AcademicAssistantService service;
    private final AcademicSecurity security;
    public record Question(String text) { }

    @GetMapping("/recommendation")
    public Result<AcademicAssistantService.Recommendation> recommendation() {
        return Result.ok(service.recommend(security.currentUser()));
    }
    @PostMapping("/ask")
    public Result<AcademicAssistantService.Answer> ask(@RequestBody Question request) {
        return Result.ok(service.ask(security.currentUser(), request == null ? null : request.text()));
    }
}
