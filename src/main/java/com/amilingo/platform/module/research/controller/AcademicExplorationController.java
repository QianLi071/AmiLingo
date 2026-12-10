package com.amilingo.platform.module.research.controller;

import com.amilingo.platform.common.dto.Result;
import com.amilingo.platform.module.paper.service.AcademicSecurity;
import com.amilingo.platform.module.research.entity.*;
import com.amilingo.platform.module.research.service.AcademicExplorationService;
import com.amilingo.platform.module.research.service.AcademicOnboardingService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequestMapping("/api/research/exploration") @RequiredArgsConstructor
public class AcademicExplorationController {
    private final AcademicExplorationService service;
    private final AcademicSecurity security;
    private final AcademicOnboardingService onboarding;
    @GetMapping("/onboarding/status") public Result<AcademicOnboardingService.Status> status(){return Result.ok(onboarding.status(security.currentUser()));}
    @PostMapping("/onboarding/complete") public Result<AcademicOnboardingService.Status> complete(@RequestBody AcademicOnboardingService.CompletionRequest request){return Result.ok(onboarding.complete(security.currentUser(),request));}
    @GetMapping("/profile") public Result<AcademicExploration> profile(){return Result.ok(service.profile(security.currentUser()));}
    @PutMapping("/profile") public Result<AcademicExploration> save(@RequestBody AcademicExplorationService.ProfileRequest request){return Result.ok(service.save(security.currentUser(),request));}
    @GetMapping("/guides") public Result<List<AcademicExplorationService.Guide>> guides(){security.currentUser();return Result.ok(service.guides());}
    @GetMapping("/readiness") public Result<AcademicExplorationService.Readiness> readiness(){return Result.ok(service.readiness(security.currentUser()));}
    @GetMapping("/items") public Result<List<AcademicExplorationItem>> items(){return Result.ok(service.list(security.currentUser()));}
    public record ItemRequest(String text){}
    @PostMapping("/items") public Result<AcademicExplorationItem> add(@RequestBody ItemRequest request){return Result.ok(service.add(security.currentUser(),request.text()));}
    @DeleteMapping("/items/{id}") public Result<Void> remove(@PathVariable Long id){service.remove(security.currentUser(),id);return Result.ok();}
}
