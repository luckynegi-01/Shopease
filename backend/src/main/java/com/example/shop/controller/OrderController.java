package com.example.shop.controller;

import com.example.shop.dto.Dtos.*;
import com.example.shop.security.AuthUser;
import com.example.shop.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orders;

    public OrderController(OrderService orders) {
        this.orders = orders;
    }

    @PostMapping("/checkout")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, List<OrderResponse>> checkout(@AuthenticationPrincipal AuthUser user,
                                                     @Valid @RequestBody CheckoutRequest req) {
        return Map.of("orders", orders.checkout(user.id(), req.shippingAddress()));
    }

    @GetMapping
    public Map<String, List<OrderResponse>> mine(@AuthenticationPrincipal AuthUser user) {
        return Map.of("orders", orders.myOrders(user.id()));
    }

    @GetMapping("/store/{slug}")
    @PreAuthorize("hasAnyRole('MERCHANT','ADMIN')")
    public Map<String, List<OrderResponse>> storeOrders(@PathVariable String slug,
                                                        @AuthenticationPrincipal AuthUser user) {
        return Map.of("orders", orders.storeOrders(slug, user));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('MERCHANT','ADMIN')")
    public OrderResponse updateStatus(@PathVariable Long id, @AuthenticationPrincipal AuthUser user,
                                      @Valid @RequestBody StatusRequest req) {
        return orders.updateStatus(id, user, req.status());
    }

    /** MOCK payment, asli payment gateway yahan jodo. */
    @PostMapping("/{id}/pay")
    public OrderResponse pay(@PathVariable Long id, @AuthenticationPrincipal AuthUser user) {
        return orders.pay(id, user.id());
    }
}
