package com.example.shop.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** Seller ko bheja gaya paisa. Har order ki ek hi row, isliye double payout nahi ho sakta. */
@Entity
@Table(name = "payouts")
@Getter @Setter @NoArgsConstructor
public class Payout {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true)
    private Long orderId;
    private long amountPaise;
    @Column(length = 80)
    private String reference; // bank UTR number
    private Instant paidAt = Instant.now();
}
