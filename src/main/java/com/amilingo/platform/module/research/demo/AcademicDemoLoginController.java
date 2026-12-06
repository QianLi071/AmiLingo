package com.amilingo.platform.module.research.demo;

import com.amilingo.platform.common.util.JwtUtil;
import com.amilingo.platform.module.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;
import java.time.Duration;
import java.util.Map;

/** One-click local demonstration only; never registered in the production profile. */
@Controller @RequestMapping("/api/research/demo") @Profile("dev")
@ConditionalOnProperty(name="academic.demo.enabled", havingValue="true") @RequiredArgsConstructor
public class AcademicDemoLoginController {
    private final UserRepository users;
    private final JwtUtil jwt;
    @Value("${academic.demo.email:}") private String demoEmail;

    @PostMapping("/enter") @ResponseBody
    public Map<String, String> enter(HttpServletRequest request, HttpServletResponse response) {
        String address = request.getRemoteAddr();
        if (!"127.0.0.1".equals(address) && !"0:0:0:0:0:0:0:1".equals(address))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (demoEmail == null || demoEmail.isBlank())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Demo account is not configured");
        var user = users.findUserByEmail(demoEmail.trim()).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Demo account is not ready"));
        response.addHeader(HttpHeaders.SET_COOKIE,
                JwtUtil.produceCookie(Duration.ofDays(1), jwt.generateToken(user)).toString());
        return Map.of("status", "signed-in");
    }
}
