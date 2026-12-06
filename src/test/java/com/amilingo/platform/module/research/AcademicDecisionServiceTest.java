package com.amilingo.platform.module.research;
import com.amilingo.platform.module.research.entity.*;
import com.amilingo.platform.module.research.repository.*;
import com.amilingo.platform.module.research.service.*;
import com.amilingo.platform.module.paper.service.PaperService;
import com.amilingo.platform.module.paper.dto.PaperDTO;
import org.junit.jupiter.api.Test;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class AcademicDecisionServiceTest {
 private final AcademicGuidanceChannelRepository channels=mock(AcademicGuidanceChannelRepository.class);
 private final AcademicDecisionRecordRepository records=mock(AcademicDecisionRecordRepository.class);
 private final PaperService papers=mock(PaperService.class);
 private final ResearchProjectService projects=mock(ResearchProjectService.class);
 private final AcademicDecisionService service=new AcademicDecisionService(channels,records,papers,projects);
 @Test void studentCanChooseLaterWithoutCreatingFormalWork(){AcademicDecisionRecord d=new AcademicDecisionRecord();d.setUserId(1L);d.setKind("PAPER");d.setDecision("LATER");when(records.findById(2L)).thenReturn(Optional.of(d));assertThrows(IllegalStateException.class,()->service.transfer(1L,2L));verifyNoInteractions(papers,projects);}
 @Test void anotherStudentsDecisionCannotBeRead(){AcademicDecisionRecord d=new AcademicDecisionRecord();d.setUserId(9L);when(records.findById(2L)).thenReturn(Optional.of(d));assertThrows(SecurityException.class,()->service.checklist(1L,2L));}
 @Test void patentConsultationDoesNotPretendToFileApplication(){AcademicDecisionRecord d=new AcademicDecisionRecord();d.setUserId(1L);d.setKind("PATENT");d.setDecision("PROCEED");d.setTitle("Method");d.setDescription("Problem");d.setEvidence("Solution");when(records.findById(2L)).thenReturn(Optional.of(d));assertThrows(IllegalStateException.class,()->service.transfer(1L,2L));verifyNoInteractions(papers,projects);}
 @Test void channelRejectsNonWebSource(){assertThrows(IllegalArgumentException.class,()->service.saveChannel(1L,new AcademicDecisionService.ChannelRequest("Office","OFFICE","javascript:alert(1)",null)));verifyNoInteractions(channels);}
 @Test void approvedPaperPreparationTransfersOnce(){AcademicDecisionRecord d=new AcademicDecisionRecord();d.setUserId(1L);d.setKind("PAPER");d.setDecision("PROCEED");d.setTitle("Research question");d.setDescription("Question and approach");d.setEvidence("Initial reading");when(records.findById(2L)).thenReturn(Optional.of(d));PaperDTO created=new PaperDTO();created.setId(11L);when(papers.create(any())).thenReturn(created);assertEquals(11L,service.transfer(1L,2L).id());assertEquals(11L,service.transfer(1L,2L).id());verify(papers,times(1)).create(any());}
}
