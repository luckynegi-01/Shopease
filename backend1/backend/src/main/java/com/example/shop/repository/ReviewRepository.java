package com.example.shop.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.example.shop.entity.Review;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    List<Review> findByProductIdOrderByIdDesc(Long productId);
    Optional<Review> findByUserIdAndProductId(Long userId, Long productId);

    @Query("select count(i) > 0 from OrderItem i where i.order.id in "
         + "(select o.id from Order o where o.user.id = ?1 and o.paymentStatus = com.example.shop.entity.PaymentStatus.PAID) "
         + "and i.product.id = ?2")
    boolean hasBought(Long userId, Long productId);
}
