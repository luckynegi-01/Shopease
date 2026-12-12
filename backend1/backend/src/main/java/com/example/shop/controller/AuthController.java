package com.example.shop.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.dto.Dtos.*;
import com.example.shop.dto.Dtos.AuthResponse;
import com.example.shop.dto.Dtos.LoginRequest;
import com.example.shop.dto.Dtos.RegisterRequest;
import com.example.shop.dto.Dtos.UserDto;
import com.example.shop.exception.ApiException;
import com.example.shop.security.AuthUser;
import com.example.shop.service.AuthService;
import com.example.shop.service.RateLimiter;
import com.example.shop.util.ClientIp;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;
    private final RateLimiter limiter;

    public AuthController(AuthService auth, RateLimiter limiter) {
        this.auth = auth;
        this.limiter = limiter;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest req) {
        return auth.register(req);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req, HttpServletRequest http) {
        String ip = ClientIp.of(http);
        String email = req.email().trim().toLowerCase();
        limiter.loginAllowed(ip, email); // block ho to yahin 429
        try {
            AuthResponse res = auth.login(req);
            limiter.loginSucceeded(email);
            return res;
        } catch (ApiException e) {
            if (e.getStatus() == HttpStatus.UNAUTHORIZED) limiter.loginFailed(ip, email);
            throw e;
        }
    }

    @GetMapping("/me")
    public UserDto me(@AuthenticationPrincipal AuthUser user) {
        return auth.me(user);
    }
}