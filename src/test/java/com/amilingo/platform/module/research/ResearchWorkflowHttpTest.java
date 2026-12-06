package com.amilingo.platform.module.research;
import com.amilingo.platform.common.config.security.AuthenticatedUser;
import com.amilingo.platform.module.paper.controller.AcademicHttpErrors;
import com.amilingo.platform.module.paper.service.*;
import com.amilingo.platform.module.patent.repository.*;
import com.amilingo.platform.module.research.repository.*;
import com.amilingo.platform.module.research.controller.ResearchWorkflowController;
import com.amilingo.platform.module.research.service.ResearchWorkflowService;
import org.junit.jupiter.api.*;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
class ResearchWorkflowHttpTest {
 ResearchWorkflowService service; MockMvc mvc;
 @BeforeEach void setup(){service=mock(ResearchWorkflowService.class);var security=new AcademicSecurity(mock(PaperAccessService.class),mock(PatentRepository.class),mock(ResearchProjectRepository.class),mock(ProjectMemberRepository.class),mock(ProjectDeliverableRepository.class),mock(PatentInventorRepository.class));var proxy=new AspectJProxyFactory(new ResearchWorkflowController(service));proxy.setProxyTargetClass(true);proxy.addAspect(security);Object controller=proxy.getProxy();mvc=MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new AcademicHttpErrors()).build();}
 void login(String role){var u=AuthenticatedUser.builder().userId(1L).username("test").role(role).build();SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(u,null,u.getAuthorities()));}
 @AfterEach void clear(){SecurityContextHolder.clearContext();}
 @Test void anonymousCannotSubmit()throws Exception{mvc.perform(post("/api/research/10/submit").contentType("application/json").content("{\"actorUserId\":1}")).andExpect(status().isUnauthorized());verifyNoInteractions(service);}
 @Test void ordinaryUserCannotApprove()throws Exception{login("USER");mvc.perform(post("/api/research/10/review").contentType("application/json").content("{\"reviewerUserId\":1,\"decision\":\"APPROVED\"}")).andExpect(status().isForbidden());verifyNoInteractions(service);}
 @Test void adminCannotForgeReviewer()throws Exception{login("ADMIN");mvc.perform(post("/api/research/10/review").contentType("application/json").content("{\"reviewerUserId\":2,\"decision\":\"APPROVED\"}")).andExpect(status().isForbidden());verifyNoInteractions(service);}
}
