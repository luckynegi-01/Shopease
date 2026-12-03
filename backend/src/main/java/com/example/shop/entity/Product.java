package com.example.shop.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "products", indexes = @Index(columnList = "store_id"))
@Getter @Setter @NoArgsConstructor
public class Product {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "store_id")
    private Store store;

    @Column(nullable = false)
    private String title;

    @Column(length = 2000)
    private String description = "";

    @Column(nullable = false)
    private long pricePaise;

    @Column(nullable = false)
    private int stock;

    private String imageUrl;

    private boolean active = true;

    private Instant createdAt = Instant.now();
}
