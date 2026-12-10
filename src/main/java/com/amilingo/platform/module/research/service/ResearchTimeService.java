package com.amilingo.platform.module.research.service;

import com.amilingo.platform.module.research.entity.*;
import com.amilingo.platform.module.research.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

/** Personal research schedule; all ownership is derived from the authenticated user. */
@Service @RequiredArgsConstructor
public class ResearchTimeService {
    private final ResearchTimeBlockRepository blocks;
    private final ResearchTimeAllocationRepository allocations;
    private final ResearchTimeEntryRepository entries;
    private final ResearchReminderRepository reminders;
    private final ProjectTaskRepository tasks;
    private final ResearchProjectRepository projects;
    private final ProjectMemberRepository members;

    public record BlockRequest(int dayOfWeek, int startMinute, int endMinute) { }
    public record AllocationRequest(Long taskId, LocalDate plannedDate, Integer minutes) { }
    public record EntryRequest(Long taskId, LocalDate workDate, Integer minutes, String note) { }
    public record ReminderRequest(Long taskId, LocalDateTime remindAt) { }
    public record Day(LocalDate date, int capacityMinutes, int plannedMinutes, int actualMinutes, boolean overloaded) { }
    public record Week(LocalDate start, LocalDate end, List<Day> days,
                       List<ResearchTimeAllocation> allocations, List<ResearchTimeEntry> entries,
                       List<ProjectTask> tasks, int capacityMinutes, int plannedMinutes, int actualMinutes) { }

    public List<ResearchTimeBlock> availability(Long user) {
        return blocks.findByUserIdOrderByDayOfWeekAscStartMinuteAsc(user);
    }

    @Transactional
    public List<ResearchTimeBlock> replaceAvailability(Long user, List<BlockRequest> request) {
        if (request == null || request.size() > 21) throw new IllegalArgumentException("Provide at most 21 weekly time blocks");
        List<BlockRequest> ordered = new ArrayList<>(request);
        ordered.sort(Comparator.comparingInt(BlockRequest::dayOfWeek).thenComparingInt(BlockRequest::startMinute));
        Map<Integer, Integer> lastEnd = new HashMap<>();
        for (BlockRequest b : ordered) {
            if (b.dayOfWeek() < 1 || b.dayOfWeek() > 7 || b.startMinute() < 0 || b.endMinute() > 1440
                    || b.startMinute() >= b.endMinute() || b.endMinute() - b.startMinute() > 480
                    || b.startMinute() < lastEnd.getOrDefault(b.dayOfWeek(), 0))
                throw new IllegalArgumentException("Invalid or overlapping time blocks");
            lastEnd.put(b.dayOfWeek(), b.endMinute());
        }
        blocks.deleteByUserId(user);
        blocks.flush();
        List<ResearchTimeBlock> saved = new ArrayList<>();
        for (BlockRequest b : ordered) {
            ResearchTimeBlock row = new ResearchTimeBlock();
            row.setUserId(user); row.setDayOfWeek(b.dayOfWeek());
            row.setStartMinute(b.startMinute()); row.setEndMinute(b.endMinute());
            saved.add(blocks.save(row));
        }
        return saved;
    }

    public Week week(Long user, LocalDate date) {
        LocalDate start = (date == null ? LocalDate.now() : date).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate end = start.plusDays(6);
        List<ResearchTimeAllocation> plan = allocations.findByUserIdAndPlannedDateBetweenOrderByPlannedDateAsc(user, start, end);
        List<ResearchTimeEntry> actual = entries.findByUserIdAndWorkDateBetweenOrderByWorkDateAsc(user, start, end);
        List<ResearchTimeBlock> available = availability(user);
        List<Day> days = new ArrayList<>();
        int totalCapacity = 0, totalPlanned = 0, totalActual = 0;
        for (int offset = 0; offset < 7; offset++) {
            LocalDate day = start.plusDays(offset);
            int weekday = day.getDayOfWeek().getValue();
            int capacity = available.stream().filter(b -> b.getDayOfWeek() == weekday).mapToInt(b -> b.getEndMinute() - b.getStartMinute()).sum();
            int planned = plan.stream().filter(a -> a.getPlannedDate().equals(day)).mapToInt(ResearchTimeAllocation::getMinutes).sum();
            int spent = actual.stream().filter(a -> a.getWorkDate().equals(day)).mapToInt(ResearchTimeEntry::getMinutes).sum();
            days.add(new Day(day, capacity, planned, spent, planned > capacity));
            totalCapacity += capacity; totalPlanned += planned; totalActual += spent;
        }
        Map<Long, ProjectTask> visible = new LinkedHashMap<>();
        for (ProjectTask t : tasks.findByAssigneeUserIdOrderByDueDateAscIdAsc(user)) {
            ResearchProject project = projects.findById(t.getProjectId()).orElse(null);
            if (project != null && (user.equals(project.getUserId())
                    || members.existsByProjectIdAndUserIdAndStatus(project.getId(), user, "ACTIVE")))
                visible.put(t.getId(), t);
        }
        for (ResearchProject p : projects.findByUserIdOrderByCreatedAtDesc(user))
            for (ProjectTask t : tasks.findByProjectIdOrderByDueDateAscIdAsc(p.getId())) visible.put(t.getId(), t);
        return new Week(start, end, days, plan, actual, new ArrayList<>(visible.values()),
                totalCapacity, totalPlanned, totalActual);
    }

    @Transactional
    public ResearchTimeAllocation allocate(Long user, AllocationRequest request) {
        if (request == null || request.plannedDate() == null || request.minutes() == null
                || request.minutes() < 15 || request.minutes() > 480)
            throw new IllegalArgumentException("Planned time must be 15–480 minutes");
        ProjectTask task = ownTask(user, request.taskId());
        ResearchTimeAllocation row = new ResearchTimeAllocation();
        row.setUserId(user); row.setProjectId(task.getProjectId()); row.setTaskId(task.getId());
        row.setPlannedDate(request.plannedDate()); row.setMinutes(request.minutes());
        return allocations.save(row);
    }
    @Transactional public void removeAllocation(Long user, Long id) {
        ResearchTimeAllocation row = allocations.findById(id).orElseThrow(() -> new IllegalArgumentException("Allocation not found"));
        if (!user.equals(row.getUserId())) throw new SecurityException("Allocation belongs to another user");
        allocations.delete(row);
    }

    @Transactional
    public ResearchTimeEntry recordTime(Long user, EntryRequest request) {
        if (request == null || request.workDate() == null || request.minutes() == null
                || request.minutes() < 1 || request.minutes() > 600 || request.workDate().isAfter(LocalDate.now())
                || request.note() != null && request.note().length() > 500)
            throw new IllegalArgumentException("Invalid time entry");
        ProjectTask task = ownTask(user, request.taskId());
        ResearchTimeEntry row = new ResearchTimeEntry();
        row.setUserId(user); row.setProjectId(task.getProjectId()); row.setTaskId(task.getId());
        row.setWorkDate(request.workDate()); row.setMinutes(request.minutes()); row.setNote(request.note());
        return entries.save(row);
    }

    @Transactional
    public ResearchReminder remind(Long user, ReminderRequest request) {
        if (request == null || request.remindAt() == null || request.remindAt().isBefore(LocalDateTime.now())
                || request.remindAt().isAfter(LocalDateTime.now().plusYears(1)))
            throw new IllegalArgumentException("Reminder must be within the next year");
        ProjectTask task = ownTask(user, request.taskId());
        ResearchReminder row = new ResearchReminder();
        row.setUserId(user); row.setProjectId(task.getProjectId()); row.setTaskId(task.getId());
        row.setRemindAt(request.remindAt());
        return reminders.save(row);
    }
    public List<ResearchReminder> dueReminders(Long user) {
        return reminders.findByUserIdAndDismissedAtIsNullAndRemindAtLessThanEqualOrderByRemindAtAsc(user, LocalDateTime.now());
    }
    @Transactional public void dismiss(Long user, Long id) {
        ResearchReminder row = reminders.findById(id).orElseThrow(() -> new IllegalArgumentException("Reminder not found"));
        if (!user.equals(row.getUserId())) throw new SecurityException("Reminder belongs to another user");
        row.setDismissedAt(LocalDateTime.now()); reminders.save(row);
    }

    private ProjectTask ownTask(Long user, Long taskId) {
        ProjectTask task = taskId == null ? null : tasks.findById(taskId).orElse(null);
        if (task == null) throw new IllegalArgumentException("Task not found");
        ResearchProject project = projects.findById(task.getProjectId()).orElseThrow(() -> new IllegalArgumentException("Project not found"));
        if (!user.equals(project.getUserId()) && (!user.equals(task.getAssigneeUserId())
                || !members.existsByProjectIdAndUserIdAndStatus(project.getId(), user, "ACTIVE")))
            throw new SecurityException("Task is not assigned to this user");
        return task;
    }
}
