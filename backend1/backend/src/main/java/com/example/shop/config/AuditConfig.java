package com.example.shop.config;

import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.example.shop.entity.AuditLog;
import com.example.shop.entity.User;
import com.example.shop.repository.AuditLogRepository;
import com.example.shop.repository.UserRepository;
import com.example.shop.security.AuthUser;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Admin aur seller ke har safal badlav ko record karta hai. Request body (password wagairah) save nahi hoti. */
@Configuration
public class AuditConfig implements WebMvcConfigurer {
    private static final Logger log = LoggerFactory.getLogger(AuditConfig.class);
    private static final Set<String> CHANGES = Set.of("POST", "PUT", "PATCH", "DELETE");

    private final AuditLogRepository logs;
    private final UserRepository users;

    public AuditConfig(AuditLogRepository logs, UserRepository users) {
        this.logs = logs;
        this.users = users;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public void afterCompletion(HttpServletRequest req, HttpServletResponse res, Object handler, Exception ex) {
                var auth = SecurityContextHolder.getContext().getAuthentication();
                if (ex != null || res.getStatus() >= 300 || !CHANGES.contains(req.getMethod())
                        || auth == null || !(auth.getPrincipal() instanceof AuthUser u)
                        || !(u.role().equals("ADMIN") || u.role().equals("MERCHANT"))) return;
                try {
                    AuditLog entry = new AuditLog();
                    entry.setUserId(u.id());
                    entry.setEmail(users.findById(u.id()).map(User::getEmail).orElse(null));
                    entry.setRole(u.role());
                    entry.setMethod(req.getMethod());
                    String path = req.getRequestURI() + (req.getQueryString() == null ? "" : "?" + req.getQueryString());
                    entry.setPath(path.substring(0, Math.min(path.length(), 300)));
                    logs.save(entry);
                } catch (Exception e) {
                    log.error("Audit log save failed for {} {}", req.getMethod(), req.getRequestURI(), e);
                }
            }
        }).addPathPatterns("/api/**");
    }
}
