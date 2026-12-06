package com.amilingo.platform.module.patent;
import com.amilingo.platform.common.config.security.AuthenticatedUser;
import com.amilingo.platform.module.paper.controller.AcademicHttpErrors;
import com.amilingo.platform.module.paper.service.*;
import com.amilingo.platform.module.patent.controller.*;
import com.amilingo.platform.module.patent.service.*;
import com.amilingo.platform.module.patent.entity.*;
import com.amilingo.platform.module.patent.repository.*;
import com.amilingo.platform.module.research.repository.*;
import org.junit.jupiter.api.*;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
class PatentWorkflowHttpTest {
 PatentWorkflowService workflow;PatentOperationsService operations;PatentInventorRepository inventors;MockMvc mvc;
 @BeforeEach void setup(){workflow=mock(PatentWorkflowService.class);operations=mock(PatentOperationsService.class);inventors=mock(PatentInventorRepository.class);
  var security=new AcademicSecurity(mock(PaperAccessService.class),mock(PatentRepository.class),mock(ResearchProjectRepository.class),mock(ProjectMemberRepository.class),mock(ProjectDeliverableRepository.class),inventors);
  var a=new AspectJProxyFactory(new PatentWorkflowController(workflow));a.setProxyTargetClass(true);a.addAspect(security);Object first=a.getProxy();
  var b=new AspectJProxyFactory(new PatentOperationsController(operations));b.setProxyTargetClass(true);b.addAspect(security);Object second=b.getProxy();
  mvc=MockMvcBuilders.standaloneSetup(first,second).setControllerAdvice(new AcademicHttpErrors(),new PatentExceptionHandler()).build();
 }
 void login(long id,String role){var u=AuthenticatedUser.builder().userId(id).username("test").role(role).build();SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(u,null,u.getAuthorities()));}
 @AfterEach void clear(){SecurityContextHolder.clearContext();}
 @Test void anonymousCannotReadFeeSummary()throws Exception{mvc.perform(get("/api/patent/1/fees/summary-by-currency").param("actorUserId","7")).andExpect(status().isUnauthorized());verifyNoInteractions(operations);}
 @Test void ordinaryUserCannotApproveDisclosure()throws Exception{login(7,"USER");mvc.perform(post("/api/patent/1/disclosure/action").contentType("application/json").content("{\"actorUserId\":7,\"action\":\"APPROVE\"}")).andExpect(status().isForbidden());verifyNoInteractions(workflow);}
 @Test void actorCannotBeForged()throws Exception{login(7,"ADMIN");mvc.perform(post("/api/patent/1/disclosure/action").contentType("application/json").content("{\"actorUserId\":8,\"action\":\"APPROVE\"}")).andExpect(status().isForbidden());verifyNoInteractions(workflow);}
 @Test void inventorConfirmationRequiresOwnIdentity()throws Exception{login(7,"USER");when(inventors.findById(3L)).thenReturn(Optional.of(PatentInventor.builder().userId(8L).build()));mvc.perform(post("/api/patent/inventors/3/confirmation").contentType("application/json").content("{\"actorUserId\":7,\"status\":\"CONFIRMED\"}")).andExpect(status().isForbidden());verifyNoInteractions(workflow);}
 @Test void ownerCanRequestCurrencySummary()throws Exception{login(7,"USER");when(operations.feeSummaries(1L,7L)).thenReturn(Map.of());mvc.perform(get("/api/patent/1/fees/summary-by-currency").param("actorUserId","7")).andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));verify(operations).feeSummaries(1L,7L);}
}
