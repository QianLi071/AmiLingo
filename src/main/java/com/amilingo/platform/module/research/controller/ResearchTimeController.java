package com.amilingo.platform.module.research.controller;

import com.amilingo.platform.common.dto.Result;
import com.amilingo.platform.module.paper.service.AcademicSecurity;
import com.amilingo.platform.module.research.entity.*;
import com.amilingo.platform.module.research.service.ResearchTimeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@RestController @RequestMapping("/api/research/time") @RequiredArgsConstructor
public class ResearchTimeController {
    private final ResearchTimeService service;
    private final AcademicSecurity security;
    @GetMapping("/availability") public Result<List<ResearchTimeBlock>> availability() { return Result.ok(service.availability(security.currentUser())); }
    @PutMapping("/availability") public Result<List<ResearchTimeBlock>> saveAvailability(@RequestBody List<ResearchTimeService.BlockRequest> blocks) {
        return Result.ok(service.replaceAvailability(security.currentUser(), blocks));
    }
    @GetMapping("/week") public Result<ResearchTimeService.Week> week(@RequestParam(required = false) LocalDate date) {
        return Result.ok(service.week(security.currentUser(), date));
    }
    @PostMapping("/allocations") public Result<ResearchTimeAllocation> allocate(@RequestBody ResearchTimeService.AllocationRequest request) {
        return Result.ok(service.allocate(security.currentUser(), request));
    }
    @DeleteMapping("/allocations/{id}") public Result<Void> removeAllocation(@PathVariable Long id) {
        service.removeAllocation(security.currentUser(), id); return Result.ok();
    }
    @PostMapping("/entries") public Result<ResearchTimeEntry> recordTime(@RequestBody ResearchTimeService.EntryRequest request) {
        return Result.ok(service.recordTime(security.currentUser(), request));
    }
    @PostMapping("/reminders") public Result<ResearchReminder> remind(@RequestBody ResearchTimeService.ReminderRequest request) {
        return Result.ok(service.remind(security.currentUser(), request));
    }
    @GetMapping("/reminders/due") public Result<List<ResearchReminder>> dueReminders() { return Result.ok(service.dueReminders(security.currentUser())); }
    @PostMapping("/reminders/{id}/dismiss") public Result<Void> dismiss(@PathVariable Long id) {
        service.dismiss(security.currentUser(), id); return Result.ok();
    }
}
