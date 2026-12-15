package com.example.shop.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "addresses", indexes = @Index(columnList = "userId"))
@Getter @Setter @NoArgsConstructor
public class Address {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long userId;
    @Column(nullable = false, length = 80)
    private String name;
    @Column(nullable = false, length = 10)
    private String phone;
    @Column(nullable = false, length = 150)
    private String line;
    @Column(nullable = false, length = 60)
    private String city;
    @Column(nullable = false, length = 60)
    private String state;
    @Column(nullable = false, length = 6)
    private String pincode;
        @Column(length = 10) private String label;
    private Boolean isDefault;
}
