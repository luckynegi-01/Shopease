package com.example.shop.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.example.shop.security.JwtAuthFilter;
import com.example.shop.security.JwtService;

@Configuration
@EnableMethodSecurity
@SuppressWarnings("unused")
public class SecurityConfig {

    @Bean
    @SuppressWarnings("unused")
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    @SuppressWarnings("unused")
    SecurityFilterChain filterChain(HttpSecurity http, JwtService jwtService) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .cors(Customizer.withDefaults())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(a -> a
                .requestMatchers("/api/health", "/api/auth/register", "/api/auth/login", "/api/auth/signup/send-otp", "/api/auth/signup/verify-otp",       
                                 "/api/auth/forgot-password", "/api/auth/verify-reset-code", "/api/auth/reset-password", "/api/payments/webhook", "/api/auth/google", "/sitemap.xml").permitAll()
                .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                // /mine ko public GET rule se pehle rakhna zaruri hai (order matter karta hai)
                .requestMatchers(HttpMethod.GET, "/api/stores/mine").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/products", "/api/stores", "/api/categories", "/api/banners").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/stores/*", "/api/stores/*/products", "/api/stores/*/profile", "/api/products/*", "/api/products/*/reviews", "/api/products/*/variants", "/api/products/*/review-extras", "/api/products/*/similar", "/api/delivery/*").permitAll()
                .anyRequest().authenticated())
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req, res, ex) -> {
                    res.setStatus(401);
                    res.setContentType("application/json;charset=UTF-8");
                    res.getWriter().write("{\"status\":401,\"error\":\"Login zaruri hai\"}");
                })
                .accessDeniedHandler((req, res, ex) -> {
                    res.setStatus(403);
                    res.setContentType("application/json;charset=UTF-8");
                    res.getWriter().write("{\"status\":403,\"error\":\"Aapko is kaam ki permission nahi hai\"}");
                }))
            .addFilterBefore(new JwtAuthFilter(jwtService), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /** CORS_ORIGINS env se aata hai. Example: https://shopease.vercel.app,https://*.vercel.app  (default "*" = sab allowed) */
    @Bean
    @SuppressWarnings("unused")
    CorsConfigurationSource corsConfigurationSource(@Value("${app.cors.origins:*}") String origins) {
        CorsConfiguration c = new CorsConfiguration();
        c.setAllowedOriginPatterns(List.of(origins.trim().split("\\s*,\\s*")));
        c.setAllowedMethods(List.of("GET", "POST", "PATCH", "PUT", "DELETE", "OPTIONS"));
        c.setAllowedHeaders(List.of("*"));
        UrlBasedCorsConfigurationSource src = new UrlBasedCorsConfigurationSource();
        src.registerCorsConfiguration("/**", c);
        return src;
    }
}
