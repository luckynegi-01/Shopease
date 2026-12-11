package com.example.shop.service;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.shop.dto.Dtos.AuthResponse;
import com.example.shop.dto.Dtos.LoginRequest;
import com.example.shop.dto.Dtos.RegisterRequest;
import com.example.shop.dto.Dtos.UserDto;
import com.example.shop.entity.Role;
import com.example.shop.entity.User;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.UserRepository;
import com.example.shop.security.AuthUser;
import com.example.shop.security.JwtService;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final SignupOtpService signupOtp;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt, SignupOtpService signupOtp) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.signupOtp = signupOtp;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        Role role = Role.CUSTOMER;
        if (req.role() != null && !req.role().isBlank()) {
            role = switch (req.role().trim().toUpperCase()) {
                case "CUSTOMER" -> Role.CUSTOMER;
                case "MERCHANT" -> Role.MERCHANT;
                default -> throw new ApiException(HttpStatus.BAD_REQUEST, "Role can be either 'customer' or 'merchant'.");
            };
        }
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "This email is already registered");
        }
        signupOtp.consume(email, req.signupToken()); // email OTP se verify hona zaruri hai
        User u = new User();
        u.setName(req.name().trim());
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(req.password()));
        u.setRole(role);
        users.save(u);
        return new AuthResponse(Mapper.user(u), jwt.generate(u));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        User u = users.findByEmail(req.email().trim().toLowerCase())
                .filter(x -> encoder.matches(req.password(), x.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Email or password is incorrect"));
        return new AuthResponse(Mapper.user(u), jwt.generate(u));
    }

    @Transactional(readOnly = true)
    public UserDto me(AuthUser auth) {
        return users.findById(auth.id())
                .map(Mapper::user)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User not found"));
    }
}