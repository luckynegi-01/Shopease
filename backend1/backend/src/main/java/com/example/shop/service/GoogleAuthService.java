package com.example.shop.service;

import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import com.example.shop.dto.Dtos.AuthResponse;
import com.example.shop.entity.Role;
import com.example.shop.entity.User;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.UserRepository;
import com.example.shop.security.JwtService;
import com.fasterxml.jackson.databind.JsonNode;

/** "Continue with Google": Google ka ID token verify karke login ya naya customer account. */
@Service
public class GoogleAuthService {
    private static final Logger log = LoggerFactory.getLogger(GoogleAuthService.class);
    private static final Set<String> ISSUERS = Set.of("accounts.google.com", "https://accounts.google.com");

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final String clientId;
    private final RestClient http = RestClient.create();

    public GoogleAuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt,
                             @Value("${app.google.client-id:}") String clientId) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.clientId = clientId.trim();
    }

    @Transactional
    public AuthResponse login(String credential) {
        if (clientId.isEmpty()) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Google login is not configured");
        JsonNode t = verify(credential);
        String email = t.path("email").asText("").trim().toLowerCase();
        boolean ok = clientId.equals(t.path("aud").asText()) && ISSUERS.contains(t.path("iss").asText())
                && "true".equals(t.path("email_verified").asText()) && !email.isEmpty();
        if (!ok) throw new ApiException(HttpStatus.UNAUTHORIZED, "Google sign-in failed");

        User u = users.findByEmail(email).orElse(null);
        if (u == null) {
            u = new User();
            String name = t.path("name").asText("").trim();
            u.setName(name.isEmpty() ? email.substring(0, email.indexOf('@')) : name);
            u.setEmail(email);
            u.setPasswordHash(encoder.encode(UUID.randomUUID().toString())); // password login ke liye "Forgot password" use hoga
            u.setRole(Role.CUSTOMER);
            users.save(u);
        } else if (u.blocked()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This account is blocked");
        } else if (u.getRole() == Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Admin accounts must sign in with a password");
        }
        return new AuthResponse(Mapper.user(u), jwt.generate(u));
    }

    private JsonNode verify(String credential) {
        try {
            JsonNode n = http.get().uri("https://oauth2.googleapis.com/tokeninfo?id_token={t}", credential)
                    .retrieve().body(JsonNode.class);
            if (n == null) throw new IllegalStateException("empty response");
            return n;
        } catch (Exception e) {
            log.warn("Google token rejected: {}", e.getMessage());
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Google sign-in failed");
        }
    }
}
