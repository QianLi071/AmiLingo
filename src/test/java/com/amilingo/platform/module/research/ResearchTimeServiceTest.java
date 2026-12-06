package com.amilingo.platform.module.research;

import com.amilingo.platform.module.research.entity.*;
import com.amilingo.platform.module.research.repository.*;
import com.amilingo.platform.module.research.service.ResearchTimeService;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ResearchTimeServiceTest {
    ResearchTimeBlockRepository blocks=mock(ResearchTimeBlockRepository.class);
    ResearchTimeAllocationRepository allocations=mock(ResearchTimeAllocationRepository.class);
    ResearchTimeEntryRepository entries=mock(ResearchTimeEntryRepository.class);
    ResearchReminderRepository reminders=mock(ResearchReminderRepository.class);
    ProjectTaskRepository tasks=mock(ProjectTaskRepository.class);
    ResearchProjectRepository projects=mock(ResearchProjectRepository.class);
    ProjectMemberRepository members=mock(ProjectMemberRepository.class);
    ResearchTimeService service=new ResearchTimeService(blocks,allocations,entries,reminders,tasks,projects,members);

    @Test void rejectsOverlappingBlocksWithoutDeletingSavedAvailability() {
        var input=List.of(new ResearchTimeService.BlockRequest(1,600,720),new ResearchTimeService.BlockRequest(1,700,800));
        assertThrows(IllegalArgumentException.class,()->service.replaceAvailability(7L,input));
        verify(blocks,never()).deleteByUserId(anyLong());
    }
    @Test void computesWeeklyCapacityAndOverload() {
        LocalDate monday=LocalDate.of(2026,12,7);
        ResearchTimeBlock block=new ResearchTimeBlock();block.setDayOfWeek(1);block.setStartMinute(600);block.setEndMinute(660);
        ResearchTimeAllocation allocation=new ResearchTimeAllocation();allocation.setPlannedDate(monday);allocation.setMinutes(90);
        when(blocks.findByUserIdOrderByDayOfWeekAscStartMinuteAsc(7L)).thenReturn(List.of(block));
        when(allocations.findByUserIdAndPlannedDateBetweenOrderByPlannedDateAsc(eq(7L),eq(monday),eq(monday.plusDays(6)))).thenReturn(List.of(allocation));
        when(entries.findByUserIdAndWorkDateBetweenOrderByWorkDateAsc(eq(7L),any(),any())).thenReturn(List.of());
        when(tasks.findByAssigneeUserIdOrderByDueDateAscIdAsc(7L)).thenReturn(List.of());
        when(projects.findByUserIdOrderByCreatedAtDesc(7L)).thenReturn(List.of());
        var result=service.week(7L,monday);
        assertEquals(60,result.capacityMinutes());assertEquals(90,result.plannedMinutes());assertTrue(result.days().getFirst().overloaded());
    }
    @Test void cannotAllocateAnotherStudentsTask() {
        ProjectTask task=new ProjectTask();task.setId(3L);task.setProjectId(4L);task.setAssigneeUserId(8L);
        ResearchProject project=new ResearchProject();project.setId(4L);project.setUserId(8L);
        when(tasks.findById(3L)).thenReturn(Optional.of(task));when(projects.findById(4L)).thenReturn(Optional.of(project));
        assertThrows(SecurityException.class,()->service.allocate(7L,new ResearchTimeService.AllocationRequest(3L,LocalDate.now(),30)));
        verify(allocations,never()).save(any());
    }
    @Test void cannotDismissAnotherStudentsReminder() {
        ResearchReminder reminder=new ResearchReminder();reminder.setUserId(8L);
        when(reminders.findById(2L)).thenReturn(Optional.of(reminder));
        assertThrows(SecurityException.class,()->service.dismiss(7L,2L));
    }
    @Test void inactiveProjectMemberCannotScheduleAnOldAssignment() {
        ProjectTask task=new ProjectTask();task.setId(3L);task.setProjectId(4L);task.setAssigneeUserId(7L);
        ResearchProject project=new ResearchProject();project.setId(4L);project.setUserId(8L);
        when(tasks.findById(3L)).thenReturn(Optional.of(task));when(projects.findById(4L)).thenReturn(Optional.of(project));
        when(members.existsByProjectIdAndUserIdAndStatus(4L,7L,"ACTIVE")).thenReturn(false);
        assertThrows(SecurityException.class,()->service.allocate(7L,new ResearchTimeService.AllocationRequest(3L,LocalDate.now(),30)));
    }
}
