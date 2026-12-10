package com.example.shop.controller;

import com.example.shop.entity.*;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.OrderRepository;
import com.example.shop.security.AuthUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

// DEMO ONLY: bina paise liye order ko PAID karta hai
@RestController
@RequestMapping("/api/orders")
public class DemoPayController {
    private final OrderRepository orders;

    public DemoPayController(OrderRepository orders) {
        this.orders = orders;
    }

    @PostMapping("/{id}/demo-pay")
    @Transactional
    public Map<String, Object> pay(@PathVariable Long id, @AuthenticationPrincipal AuthUser user) {
        Order o = orders.findWithLockById(id).filter(x -> x.getUser().getId().equals(user.id()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
        if (o.getStatus() == OrderStatus.CANCELLED || o.getPaymentStatus() == PaymentStatus.PAID) {
            throw new ApiException(HttpStatus.CONFLICT, "This order cannot be paid");
        }
        o.setPaymentStatus(PaymentStatus.PAID);
        if (o.getStatus() == OrderStatus.PENDING) o.setStatus(OrderStatus.CONFIRMED);
        return Map.of("ok", true);
    }
}