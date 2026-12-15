package com.example.shop.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.dto.Dtos.AuthResponse;
import com.example.shop.service.GoogleAuthService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/auth")
public class GoogleAuthController {
    public record GoogleRequest(@NotBlank @Size(max = 4000) String credential) {}

    private final GoogleAuthService google;

    public GoogleAuthController(GoogleAuthService google) {
        this.google = google;
    }

    @PostMapping("/google")
    public AuthResponse google(@Valid @RequestBody GoogleRequest req) {
        return google.login(req.credential());
    }
}
