package com.example.shop.repository;

import com.example.shop.entity.StoreProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StoreProfileRepository extends JpaRepository<StoreProfile, Long> {
    Optional<StoreProfile> findByStoreId(Long storeId);
}
