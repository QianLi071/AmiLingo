package com.amilingo.platform.module.user;

import com.amilingo.platform.GlobalExceptionHandler;
import com.amilingo.platform.common.aspect.RequireAuthAspect;
import com.amilingo.platform.common.config.security.SecurityUtil;
import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.common.util.JwtUtil;
import com.amilingo.platform.component.ILoginStrategy;
import com.amilingo.platform.component.LoginStrategyFactory;
import com.amilingo.platform.component.login.LoginSecurityService;
import com.amilingo.platform.component.services.MailService;
import com.amilingo.platform.component.services.SmsService;
import com.amilingo.platform.module.pet.service.PetService;
import com.amilingo.platform.module.user.controller.AuthController;
import com.amilingo.platform.module.user.controller.UserController;
import com.amilingo.platform.module.user.entity.user.User;
import com.amilingo.platform.module.user.service.UserPrivacyService;
import com.amilingo.platform.module.user.service.UserService;
import com.amilingo.platform.module.user.service.UserStatsService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.http.HttpStatus;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * HTTP-level tests for the real portal login chain (CH-01 in the traceability matrix).
 *
 * <p>Uses standalone MockMvc with Mockito collaborators, so no Spring context, database,
 * mail server or SMS gateway is required. The {@link RequireAuthAspect} is attached
 * explicitly with an {@link AspectJProxyFactory} to verify the anonymous 401 guard that
 * the smoke script previously checked only by hand.</p>
 */
class PortalAuthHttpTest {

    private static final String LOGIN_BODY = """
            {"loginType":"EMAIL_PWD","credential":{
              "email":"tester@example.test","password":"pw123","deviceId":"dev-1"}}
            """;

    private JwtUtil jwtUtil;
    private LoginStrategyFactory strategyFactory;
    private ILoginStrategy strategy;
    private LoginSecurityService loginSecurityService;
    private MockMvc authMvc;
    private User user;
    private Object savedEnvironment;

    @BeforeEach
    void setup() {
        // SecurityUtil keeps a static Environment; pin it to a profile-less mock so the
        // dev-profile fallback user (id 1) cannot make the anonymous 401 case pass by accident.
        savedEnvironment = ReflectionTestUtils.getField(SecurityUtil.class, "environment");
        ReflectionTestUtils.setField(SecurityUtil.class, "environment", new MockEnvironment());

        jwtUtil = mock(JwtUtil.class);
        strategyFactory = mock(LoginStrategyFactory.class);
        strategy = mock(ILoginStrategy.class);
        loginSecurityService = mock(LoginSecurityService.class);

        AuthController controller = new AuthController(
                jwtUtil, mock(UserService.class), strategyFactory, mock(MailService.class),
                loginSecurityService, mock(SmsService.class), mock(PetService.class));
        authMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        user = new User();
        user.setId(7L);
        user.setEmail("tester@example.test");
        user.setUsername("tester");
    }

    @AfterEach
    void cleanup() {
        ReflectionTestUtils.setField(SecurityUtil.class, "environment", savedEnvironment);
        SecurityContextHolder.clearContext();
    }

    private void validCredentials() {
        when(strategyFactory.getStrategy("EMAIL_PWD")).thenReturn(strategy);
        when(strategy.authenticate(anyMap())).thenReturn(user);
        when(strategy.requiresDeviceTrustVerification()).thenReturn(true);
        when(jwtUtil.generateToken(user)).thenReturn("test-token");
    }

    @Test
    void validCredentialsIssueHttpOnlyCookie() throws Exception {
        validCredentials();
        when(loginSecurityService.evaluate(eq(user), any(HttpServletRequest.class), nullable(String.class)))
                .thenReturn(null);

        authMvc.perform(post("/api/v1/auth/portal/login")
                        .contentType("application/json").content(LOGIN_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.verificationRequired").value(false))
                .andExpect(jsonPath("$.data.user.email").value("tester@example.test"))
                .andExpect(header().string("Set-Cookie",
                        org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsString("access_token=test-token"),
                                org.hamcrest.Matchers.containsString("HttpOnly"))));

        verify(jwtUtil).generateToken(user);
        verify(loginSecurityService).evaluate(eq(user), any(HttpServletRequest.class), eq("dev-1"));
    }

    @Test
    void badCredentialsReturn400AndNoCookie() throws Exception {
        when(strategyFactory.getStrategy("EMAIL_PWD")).thenReturn(strategy);
        when(strategy.authenticate(anyMap()))
                .thenThrow(new ApiException(HttpStatus.BAD_REQUEST, "邮箱或密码错误"));

        authMvc.perform(post("/api/v1/auth/portal/login")
                        .contentType("application/json").content(LOGIN_BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("邮箱或密码错误"))
                .andExpect(header().doesNotExist("Set-Cookie"));

        verifyNoInteractions(jwtUtil, loginSecurityService);
    }

    @Test
    void untrustedDeviceReturnsChallengeWithoutCookie() throws Exception {
        validCredentials();
        when(loginSecurityService.evaluate(eq(user), any(HttpServletRequest.class), nullable(String.class)))
                .thenReturn(new LoginSecurityService.LoginChallenge("ch-1", "t***@example.test"));

        authMvc.perform(post("/api/v1/auth/portal/login")
                        .contentType("application/json").content(LOGIN_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verificationRequired").value(true))
                .andExpect(jsonPath("$.data.challengeId").value("ch-1"))
                .andExpect(jsonPath("$.data.maskedEmail").value("t***@example.test"))
                .andExpect(header().doesNotExist("Set-Cookie"));

        verify(jwtUtil, never()).generateToken(any());
    }

    @Test
    void anonymousMeIs401() throws Exception {
        UserService userService = mock(UserService.class);
        UserController controller = new UserController(userService, mock(MailService.class),
                mock(SmsService.class), mock(UserStatsService.class), mock(UserPrivacyService.class));
        AspectJProxyFactory factory = new AspectJProxyFactory(controller);
        factory.setProxyTargetClass(true);
        factory.addAspect(new RequireAuthAspect());
        Object proxiedController = factory.getProxy();
        MockMvc mvc = MockMvcBuilders.standaloneSetup(proxiedController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(userService);
    }
}
