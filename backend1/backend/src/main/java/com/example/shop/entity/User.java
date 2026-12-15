package com.example.shop.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "users")
@Getter @Setter @NoArgsConstructor
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role = Role.CUSTOMER;

    private Instant createdAt = Instant.now();
    private Boolean blocked;

    public boolean blocked() { return Boolean.TRUE.equals(blocked); 
        
    }
        @Column(length = 10) private String phone;
    @Column(length = 10) private String gender;
    @Column(length = 10) private String dob;          // yyyy-MM-dd
    @Column(length = 150) private String bio;
    @Column(length = 500) private String avatarUrl;
    @Column(length = 500) private String prefs;       // JSON
}
