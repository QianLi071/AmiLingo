package com.amilingo.platform.common.config.security;

import com.amilingo.platform.common.exceptions.UserNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import java.util.Arrays;

@Slf4j
@Component
public class SecurityUtil {

    private static Environment environment;

    public SecurityUtil(Environment environment) {
        SecurityUtil.environment = environment;
    }

    public static AuthenticatedUser getCurrentAuthenticatedUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser)) {
            return null;
        }
        return (AuthenticatedUser) authentication.getPrincipal();
    }

    public static Long getCurrentUserId() {
        AuthenticatedUser user = getCurrentAuthenticatedUser();
        if (user != null){
            return user.getUserId();
        }
        // 开发环境（dev profile）无认证时回退默认用户 1，便于本地联调；生产仍抛异常
        if (isDevProfile()) {
            return 1L;
        }
        throw new UserNotFoundException("找不到该user_id");
    }

    private static boolean isDevProfile() {
        return environment != null && Arrays.asList(environment.getActiveProfiles()).contains("dev");
    }


    public static UserDetails getCurrentUserDetails() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserDetails)) {
            log.warn("No authenticated user found");
            return null;
        }
        return (UserDetails) authentication.getPrincipal();
    }

    public static String getCurrentUsername() {
        UserDetails userDetails = getCurrentUserDetails();
        return userDetails != null ? userDetails.getUsername() : null;
    }

    public static boolean isAuthenticated() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        log.info("Auth Object: {}", authentication);
        return authentication != null && authentication.isAuthenticated() &&
                !(authentication.getPrincipal() instanceof String) &&
                getCurrentUserId() != null;
    }

    public static void requireAuthentication() {
        if (!isAuthenticated()) {
            throw new SecurityException("User not authenticated");
        }
    }

    public static boolean isAdmin() {
        AuthenticatedUser user = getCurrentAuthenticatedUser();
        log.info("User:{}", user);
        return user != null && user.getRole() != null
                && "ADMIN".equals(user.getRole());
    }

    public static void requireAdmin() {
        if (!isAdmin()) {
            throw new SecurityException("Admin permission required");
        }
    }
}
