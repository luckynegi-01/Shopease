package com.example.shop.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** Buyer ka sawaal aur seller ka jawab. Sirf un dono ko (aur admin ko) dikhta hai. */
@Entity
@Table(name = "questions", indexes = { @Index(columnList = "buyerId"), @Index(columnList = "sellerId") })
@Getter @Setter @NoArgsConstructor
public class Question {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long productId;
    private Long buyerId;
    private Long sellerId;
    private String productTitle;
    @Column(nullable = false, length = 500)
    private String question;
    @Column(length = 1000)
    private String answer;
    private Instant createdAt = Instant.now();
}
