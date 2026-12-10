package com.amilingo.platform.module.research.service;

import com.amilingo.platform.module.paper.service.AcademicSecurity;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Applies only to paper, patent and research controllers, never the shared login module. */
@Aspect @Component @RequiredArgsConstructor
public class AcademicOnboardingGate {
    private final AcademicSecurity security;
    private final AcademicOnboardingService onboarding;

    @Around("execution(public * com.amilingo.platform.module.paper.controller.*Controller.*(..)) || execution(public * com.amilingo.platform.module.patent.controller.*Controller.*(..)) || execution(public * com.amilingo.platform.module.research.controller.*Controller.*(..))")
    public Object requireCheckIn(ProceedingJoinPoint call) throws Throwable {
        var method = ((MethodSignature) call.getSignature()).getMethod();
        if (method.getDeclaringClass().getSimpleName().equals("AcademicExplorationController")
                && (method.getName().equals("status") || method.getName().equals("complete")))
            return call.proceed();
        var status = onboarding.status(security.currentUser());
        if (!status.completed() && !status.optional())
            throw new ResponseStatusException(HttpStatus.PRECONDITION_REQUIRED, "Complete the academic check-in first");
        return call.proceed();
    }
}
