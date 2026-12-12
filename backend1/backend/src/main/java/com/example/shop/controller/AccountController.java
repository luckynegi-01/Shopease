package com.example.shop.controller;

import com.example.shop.entity.User;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.UserRepository;
import com.example.shop.security.AuthUser;
import com.example.shop.service.RateLimiter;
import com.example.shop.util.ClientIp;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/account")
public class AccountController {
    public record ChangePassword(@NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 72, message = "The password must be 8 to 72 characters long.") String newPassword) {}

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final RateLimiter limiter;

    public AccountController(UserRepository users, PasswordEncoder encoder, RateLimiter limiter) {
        this.users = users;
        this.encoder = encoder;
        this.limiter = limiter;
    }

    @PostMapping("/password")
    public Map<String, Object> password(@AuthenticationPrincipal AuthUser me,
                                        @Valid @RequestBody ChangePassword req, HttpServletRequest http) {
        User u = users.findById(me.id())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        String ip = ClientIp.of(http);
        limiter.loginAllowed(ip, u.getEmail());
        if (!encoder.matches(req.currentPassword(), u.getPasswordHash())) {
            limiter.loginFailed(ip, u.getEmail());
            throw new ApiException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        limiter.loginSucceeded(u.getEmail());
        u.setPasswordHash(encoder.encode(req.newPassword()));
        users.save(u);
        return Map.of("ok", true);
    }
}