package com.example.shop.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "recent_views", uniqueConstraints = @UniqueConstraint(columnNames = {"userId", "productId"}))
@Getter @Setter @NoArgsConstructor
public class RecentView {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long userId;
    @Column(nullable = false)
    private Long productId;
    private Instant viewedAt = Instant.now();
}
