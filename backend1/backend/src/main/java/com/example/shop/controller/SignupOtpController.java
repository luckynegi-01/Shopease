package com.example.shop.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.service.RateLimiter;
import com.example.shop.service.SignupOtpService;
import com.example.shop.util.ClientIp;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

@RestController
@RequestMapping("/api/auth/signup")
public class SignupOtpController {
    public record SendOtp(@NotBlank String name, @NotBlank @Email String email) {}

    public record VerifyOtp(@NotBlank @Email String email,
                            @NotBlank @Pattern(regexp = "\\d{6}", message = "The code must be 6 digits.") String code) {}

    private final SignupOtpService service;
    private final RateLimiter limiter;

    public SignupOtpController(SignupOtpService service, RateLimiter limiter) {
        this.service = service;
        this.limiter = limiter;
    }

    @PostMapping("/send-otp")
    public Map<String, Object> send(@Valid @RequestBody SendOtp req, HttpServletRequest http) {
        limiter.otpSend("signup", req.email(), ClientIp.of(http));
        service.request(req.name(), req.email());
        return Map.of("ok", true, "message", "A 6-digit code has been sent to your email.");
    }

    @PostMapping("/verify-otp")
    public Map<String, Object> verify(@Valid @RequestBody VerifyOtp req) {
        return Map.of("signupToken", service.verify(req.email(), req.code()));
    }
}