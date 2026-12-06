package com.amilingo.platform.module.research.controller;
import com.amilingo.platform.common.dto.Result;
import com.amilingo.platform.module.paper.service.AcademicSecurity;
import com.amilingo.platform.module.research.entity.*;
import com.amilingo.platform.module.research.service.ResearchDiscoveryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController @RequestMapping("/api/research/discovery") @RequiredArgsConstructor
public class ResearchDiscoveryController {
 private final ResearchDiscoveryService service;private final AcademicSecurity security;
 @GetMapping("/directions") public Result<List<ResearchDiscoveryService.Direction>> directions(){security.currentUser();return Result.ok(service.directions());}
 @GetMapping("/starter-tasks") public Result<Collection<ResearchDiscoveryService.StarterTask>> tasks(){security.currentUser();return Result.ok(service.starterTasks());}
 @PostMapping("/activities") public Result<ExplorationActivity> submit(@RequestBody ResearchDiscoveryService.ActivityRequest r){return Result.ok(service.submit(security.currentUser(),r));}
 @GetMapping("/activities") public Result<List<ExplorationActivity>> activities(){return Result.ok(service.myActivities(security.currentUser()));}
 public record ReflectionRequest(String reflection){}
 @PutMapping("/activities/{id}/reflection") public Result<ExplorationActivity> reflect(@PathVariable Long id,@RequestBody ReflectionRequest r){return Result.ok(service.reflect(security.currentUser(),id,r.reflection()));}
 @PutMapping("/opportunities/{id}/details") public Result<ResearchOpportunityDetails> details(@PathVariable Long id,@RequestBody ResearchDiscoveryService.OpportunityRequest r){return Result.ok(service.updateDetails(security.currentUser(),id,r));}
 @GetMapping("/opportunities/{id}/fit") public Result<ResearchDiscoveryService.Fit> fit(@PathVariable Long id){return Result.ok(service.fit(security.currentUser(),id));}
 @GetMapping("/opportunities/{id}/preparation") public Result<ResearchDiscoveryService.Preparation> preparation(@PathVariable Long id){return Result.ok(service.preparation(security.currentUser(),id));}
 @PostMapping("/bookmarks/{id}") public Result<OpportunityBookmark> bookmark(@PathVariable Long id){return Result.ok(service.bookmark(security.currentUser(),id));}
 @DeleteMapping("/bookmarks/{id}") public Result<Void> unbookmark(@PathVariable Long id){service.unbookmark(security.currentUser(),id);return Result.ok();}
 @GetMapping("/bookmarks") public Result<List<ResearchDiscoveryService.Fit>> bookmarks(){return Result.ok(service.saved(security.currentUser()));}
}
