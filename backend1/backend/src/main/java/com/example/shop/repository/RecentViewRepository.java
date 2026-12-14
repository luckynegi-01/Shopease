package com.example.shop.repository;

import com.example.shop.entity.RecentView;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RecentViewRepository extends JpaRepository<RecentView, Long> {
    Optional<RecentView> findByUserIdAndProductId(Long userId, Long productId);
    List<RecentView> findByUserIdOrderByViewedAtDesc(Long userId);
}
