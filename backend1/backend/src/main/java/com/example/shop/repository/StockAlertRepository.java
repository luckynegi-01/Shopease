package com.example.shop.repository;

import com.example.shop.entity.StockAlert;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockAlertRepository extends JpaRepository<StockAlert, Long> {
    boolean existsByUserIdAndProductId(Long userId, Long productId);
}
