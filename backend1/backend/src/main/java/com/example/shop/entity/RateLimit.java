package com.example.shop.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Database mein saved rate-limit counter (restart ya multiple instances par bhi kaam karta hai). */
@Entity
@Table(name = "rate_limits")
@Getter @Setter @NoArgsConstructor
public class RateLimit {
    @Id
    @Column(name = "limit_key", length = 190)
    private String bucket;

    @Column(nullable = false)
    private int hits;

    @Column(nullable = false)
    private Instant windowStart;
}