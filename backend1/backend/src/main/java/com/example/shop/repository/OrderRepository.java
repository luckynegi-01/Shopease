package com.example.shop.repository;

import com.example.shop.entity.Order;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Order> findWithLockById(Long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Order> findWithLockByRazorpayOrderId(String razorpayOrderId);
    List<Order> findByUserIdOrderByIdDesc(Long userId);
    List<Order> findByStoreIdOrderByIdDesc(Long storeId);
}