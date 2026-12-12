package com.example.shop.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.service.PasswordResetService;
import com.example.shop.service.RateLimiter;
import com.example.shop.util.ClientIp;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/auth")
public class PasswordResetController {
    public record ForgotRequest(@NotBlank @Email String email) {}

    public record VerifyRequest(@NotBlank @Email String email,
                                @NotBlank @Pattern(regexp = "\\d{6}", message = "The code must be 6 digits.") String code) {}

    public record ResetRequest(@NotBlank String resetToken,
                               @NotBlank @Size(min = 8, message = "The password must be at least 8 characters long.") String newPassword) {}

    private final PasswordResetService service;
    private final RateLimiter limiter;

    public PasswordResetController(PasswordResetService service, RateLimiter limiter) {
        this.service = service;
        this.limiter = limiter;
    }

    @PostMapping("/forgot-password")
    public Map<String, Object> forgot(@Valid @RequestBody ForgotRequest req, HttpServletRequest http) {
        limiter.otpSend("reset", req.email(), ClientIp.of(http));
        service.request(req.email());
        return Map.of("ok", true, "message", "If an account exists for this email, a code has been sent.");
    }

    @PostMapping("/verify-reset-code")
    public Map<String, Object> verify(@Valid @RequestBody VerifyRequest req) {
        return Map.of("resetToken", service.verify(req.email(), req.code()));
    }

    @PostMapping("/reset-password")
    public Map<String, Object> reset(@Valid @RequestBody ResetRequest req) {
        service.reset(req.resetToken(), req.newPassword());
        return Map.of("ok", true);
    }
}