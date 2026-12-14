package com.example.shop.config;

import com.example.shop.entity.User;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.UserRepository;
import com.example.shop.security.AuthUser;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Block kiya hua user purane login token se bhi kuch nahi kar sakta. */
@Configuration
public class BlockedUserConfig implements WebMvcConfigurer {
    private final UserRepository users;

    public BlockedUserConfig(UserRepository users) {
        this.users = users;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(jakarta.servlet.http.HttpServletRequest req,
                                     jakarta.servlet.http.HttpServletResponse res, Object handler) {
                var auth = SecurityContextHolder.getContext().getAuthentication();
                if (auth != null && auth.getPrincipal() instanceof AuthUser u
                        && users.findById(u.id()).map(User::blocked).orElse(true)) {
                    throw new ApiException(HttpStatus.FORBIDDEN, "Your account is blocked. Contact support.");
                }
                return true;
            }
        }).addPathPatterns("/api/**");
    }
}
