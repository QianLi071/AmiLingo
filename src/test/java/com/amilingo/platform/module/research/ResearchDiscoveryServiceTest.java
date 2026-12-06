package com.amilingo.platform.module.research;
import com.amilingo.platform.module.research.entity.*;
import com.amilingo.platform.module.research.repository.*;
import com.amilingo.platform.module.research.service.ResearchDiscoveryService;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ResearchDiscoveryServiceTest {
 private final ExplorationActivityRepository activities=mock(ExplorationActivityRepository.class);
 private final ResearchOpportunityDetailsRepository details=mock(ResearchOpportunityDetailsRepository.class);
 private final OpportunityBookmarkRepository bookmarks=mock(OpportunityBookmarkRepository.class);
 private final ResearchProjectRepository projects=mock(ResearchProjectRepository.class);
 private final AcademicExplorationRepository profiles=mock(AcademicExplorationRepository.class);
 private final ResearchDiscoveryService service=new ResearchDiscoveryService(activities,details,bookmarks,projects,profiles);
 @Test void starterTaskRequiresRealResponse(){assertThrows(IllegalArgumentException.class,()->service.submit(1L,new ResearchDiscoveryService.ActivityRequest("QUESTION_BREAKDOWN"," ",null)));verifyNoInteractions(activities);}
 @Test void reflectionIsOwnerOnly(){ExplorationActivity a=new ExplorationActivity();a.setUserId(2L);when(activities.findById(3L)).thenReturn(Optional.of(a));assertThrows(SecurityException.class,()->service.reflect(1L,3L,"Interesting"));verify(activities,never()).save(any());}
 @Test void unpublishedProjectCannotBeComparedOrBookmarked(){ResearchProject p=new ResearchProject();p.setApplicationStatus("DRAFT");p.setStatus("ONGOING");when(projects.findById(4L)).thenReturn(Optional.of(p));assertThrows(IllegalArgumentException.class,()->service.fit(1L,4L));assertThrows(IllegalArgumentException.class,()->service.bookmark(1L,4L));}
 @Test void ownerOnlyMayEditOpportunity(){ResearchProject p=new ResearchProject();p.setUserId(2L);when(projects.findById(4L)).thenReturn(Optional.of(p));assertThrows(SecurityException.class,()->service.updateDetails(1L,4L,new ResearchDiscoveryService.OpportunityRequest("skills","English","remote",3,LocalDate.now().plusDays(5),null,null)));verifyNoInteractions(details);}
 @Test void fitExplainsTimeAndMissingRequirements(){ResearchProject p=new ResearchProject();p.setApplicationStatus("APPROVED");p.setStatus("ONGOING");when(projects.findById(4L)).thenReturn(Optional.of(p));ResearchOpportunityDetails d=new ResearchOpportunityDetails();d.setWeeklyHours(5);when(details.findById(4L)).thenReturn(Optional.of(d));AcademicExploration profile=new AcademicExploration();profile.setWeeklyTime("ONE_TO_THREE");when(profiles.findById(1L)).thenReturn(Optional.of(profile));var fit=service.fit(1L,4L);assertEquals("REVIEW",fit.match());assertFalse(fit.unknowns().isEmpty());}
}
