package com.example.shop.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "store_profiles")
@Getter @Setter @NoArgsConstructor
public class StoreProfile {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true)
    private Long storeId;
    @Column(length = 600)
    private String logoUrl;
    @Column(length = 600)
    private String bannerUrl;
    @Column(length = 2000)
    private String about;
}
