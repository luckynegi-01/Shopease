package com.example.shop.repository;

import com.example.shop.entity.Store;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StoreRepository extends JpaRepository<Store, Long> {
    Optional<Store> findBySlug(String slug);
    boolean existsBySlug(String slug);
    List<Store> findByOwnerId(Long ownerId);
}
