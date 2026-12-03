package com.example.shop.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Ek forgot-password request. Code aur reset token kabhi plain text mein save nahi hote, sirf hash.
 * Step 1: code bheja gaya (codeHash). Step 2: code sahi mila -> verified=true + resetTokenHash.
 */
@Entity
@Table(name = "password_resets")
@Getter @Setter @NoArgsConstructor
public class PasswordReset {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(nullable = false, length = 100)
    private String codeHash;

    @Column(length = 64, unique = true)
    private String resetTokenHash;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private int attempts = 0;

    @Column(nullable = false)
    private boolean verified = false;

    private Instant createdAt = Instant.now();
}
