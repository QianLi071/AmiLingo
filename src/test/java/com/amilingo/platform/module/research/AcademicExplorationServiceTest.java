package com.amilingo.platform.module.research;

import com.amilingo.platform.module.research.entity.*;
import com.amilingo.platform.module.research.repository.*;
import com.amilingo.platform.module.research.service.AcademicExplorationService;
import org.junit.jupiter.api.Test;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AcademicExplorationServiceTest {
    private final AcademicExplorationRepository profiles=mock(AcademicExplorationRepository.class);
    private final AcademicExplorationItemRepository items=mock(AcademicExplorationItemRepository.class);
    private final AcademicExplorationService service=new AcademicExplorationService(profiles,items);
    @Test void studentMayChooseToPause(){
        when(profiles.save(any())).thenAnswer(a->a.getArgument(0));
        var saved=service.save(7L,new AcademicExplorationService.ProfileRequest("PAUSE","  data science  ","NONE","NONE"));
        assertEquals(7L,saved.getUserId());assertEquals("data science",saved.getInterest());
        when(profiles.findById(7L)).thenReturn(Optional.of(saved));
        assertEquals("PAUSE",service.readiness(7L).nextStep());
    }
    @Test void invalidChoicesCannotBeStored(){assertThrows(IllegalArgumentException.class,()->service.save(7L,new AcademicExplorationService.ProfileRequest("APPROVED","", "NONE","UNSURE")));verifyNoInteractions(profiles);}
    @Test void recommendationUsesGoalAndTimeWithoutAbilityScore(){
        AcademicExploration p=new AcademicExploration();p.setGoal("EXPLORE");p.setExperience("NONE");p.setWeeklyTime("ONE_TO_THREE");
        when(profiles.findById(7L)).thenReturn(Optional.of(p));
        var result=service.readiness(7L);assertEquals("TRY_SMALL_ACTIVITY",result.nextStep());assertFalse(result.hasExperience());
    }
    @Test void cannotRemoveAnotherStudentsItem(){
        AcademicExplorationItem item=new AcademicExplorationItem();item.setUserId(8L);
        when(items.findById(2L)).thenReturn(Optional.of(item));
        assertThrows(SecurityException.class,()->service.remove(7L,2L));verify(items,never()).delete(any());
    }
}
