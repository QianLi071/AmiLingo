package com.amilingo.platform.module.research;

import com.amilingo.platform.common.util.JwtUtil;
import com.amilingo.platform.module.research.demo.AcademicDemoLoginController;
import com.amilingo.platform.module.user.entity.user.User;
import com.amilingo.platform.module.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AcademicDemoLoginControllerTest {
    @Test void oneClickEntryUsesOnlyTheConfiguredLocalAccount() {
        var users=mock(UserRepository.class);var jwt=mock(JwtUtil.class);
        var controller=new AcademicDemoLoginController(users,jwt);
        ReflectionTestUtils.setField(controller,"demoEmail","demo@example.test");
        var request=new MockHttpServletRequest();request.setRemoteAddr("127.0.0.1");
        var response=new MockHttpServletResponse();
        var user=new User();user.setId(42L);user.setEmail("demo@example.test");
        when(users.findUserByEmail("demo@example.test")).thenReturn(Optional.of(user));
        when(jwt.generateToken(user)).thenReturn("demo-test-token");
        assertEquals("signed-in",controller.enter(request,response).get("status"));
        assertNotNull(response.getHeader("Set-Cookie"));
        request.setRemoteAddr("10.0.0.2");
        assertEquals(403,assertThrows(ResponseStatusException.class,()->controller.enter(request,response)).getStatusCode().value());
    }
}
