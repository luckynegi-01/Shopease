package com.example.shop.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.shop.entity.PaymentFailure;

public interface PaymentFailureRepository extends JpaRepository<PaymentFailure, Long> {
    boolean existsByPaymentId(String paymentId);
}
