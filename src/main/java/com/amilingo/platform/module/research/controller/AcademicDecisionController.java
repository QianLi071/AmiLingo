package com.amilingo.platform.module.research.controller;
import com.amilingo.platform.common.dto.Result;
import com.amilingo.platform.module.paper.service.AcademicSecurity;
import com.amilingo.platform.module.research.entity.*;
import com.amilingo.platform.module.research.service.AcademicDecisionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController @RequestMapping("/api/research/decisions") @RequiredArgsConstructor
public class AcademicDecisionController {
 private final AcademicDecisionService service;private final AcademicSecurity security;
 @GetMapping("/channels") public Result<List<AcademicGuidanceChannel>> channels(){return Result.ok(service.channels(security.currentUser()));}
 @PostMapping("/channels") public Result<AcademicGuidanceChannel> channel(@RequestBody AcademicDecisionService.ChannelRequest r){return Result.ok(service.saveChannel(security.currentUser(),r));}
 @GetMapping("/contact-questions") public Result<List<String>> questions(){security.currentUser();return Result.ok(service.contactQuestions());}
 @GetMapping("/{id}/contact-draft") public Result<String> draft(@PathVariable Long id){return Result.ok(service.contactDraft(security.currentUser(),id));}
 @GetMapping public Result<List<AcademicDecisionRecord>> records(){return Result.ok(service.records(security.currentUser()));}
 @PostMapping public Result<AcademicDecisionRecord> save(@RequestBody AcademicDecisionService.DecisionRequest r){return Result.ok(service.save(security.currentUser(),r));}
 @GetMapping("/{id}/checklist") public Result<AcademicDecisionService.Checklist> checklist(@PathVariable Long id){return Result.ok(service.checklist(security.currentUser(),id));}
 @PostMapping("/{id}/transfer") public Result<AcademicDecisionService.Transfer> transfer(@PathVariable Long id){return Result.ok(service.transfer(security.currentUser(),id));}
}
