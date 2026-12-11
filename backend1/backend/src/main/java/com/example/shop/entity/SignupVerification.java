package com.example.shop.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Signup ke time email verify karne ka OTP. Code aur token sirf hash ke roop mein save hote hain. */
@Entity
@Table(name = "signup_verifications")
@Getter @Setter @NoArgsConstructor
public class SignupVerification {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 190)
    private String email;

    @Column(nullable = false, length = 100)
    private String codeHash;

    @Column(length = 64)
    private String tokenHash;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private int attempts = 0;

    @Column(nullable = false)
    private boolean verified = false;

    private Instant createdAt = Instant.now();
}