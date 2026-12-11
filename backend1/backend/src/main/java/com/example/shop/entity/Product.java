package com.example.shop.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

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
    private String brand;
    private Long mrpPaise;
    @Column(columnDefinition = "TEXT") private String images;
    @Column(columnDefinition = "TEXT") private String features;
    @Column(columnDefinition = "TEXT") private String specs;
    private String delivery;
    private String returnPolicy;
    private String category;
    private boolean active = true;
    private Instant createdAt = Instant.now();
}