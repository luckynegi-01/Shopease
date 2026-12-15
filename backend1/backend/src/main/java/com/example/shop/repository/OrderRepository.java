package com.example.shop.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.shop.entity.Order;

import jakarta.persistence.LockModeType;

public interface OrderRepository extends JpaRepository<Order, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Order> findWithLockById(Long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Order> findWithLockByRazorpayOrderId(String razorpayOrderId);
    @Query("select o.id from Order o where o.razorpayPaymentId = :paymentId")
    Optional<Long> findIdByRazorpayPaymentId(@Param("paymentId") String paymentId);
    List<Order> findByUserIdOrderByIdDesc(Long userId);
    List<Order> findByStoreIdOrderByIdDesc(Long storeId);

    /** Online orders jinka payment cutoff se pehle tak nahi aaya. */
    @Query("select o.id from Order o where o.status = com.example.shop.entity.OrderStatus.PENDING "
         + "and o.paymentStatus = com.example.shop.entity.PaymentStatus.UNPAID "
         + "and (o.paymentMethod is null or o.paymentMethod <> 'COD') and o.createdAt < :cutoff")
    List<Long> findExpiredUnpaidIds(@Param("cutoff") Instant cutoff);
}