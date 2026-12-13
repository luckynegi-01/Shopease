package com.example.shop.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.dto.Dtos.*;
import com.example.shop.dto.Dtos.CancelRequest;
import com.example.shop.dto.Dtos.CheckoutRequest;
import com.example.shop.dto.Dtos.OrderResponse;
import com.example.shop.dto.Dtos.StatusRequest;
import com.example.shop.security.AuthUser;
import com.example.shop.service.OrderService;

import jakarta.validation.Valid;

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

    /** Customer apna order ship hone se pehle cancel kar sakta hai. Paid order ka refund automatic hota hai. */
    @PostMapping("/{id}/cancel")
    public OrderResponse cancel(@PathVariable Long id, @AuthenticationPrincipal AuthUser user,
                                @Valid @RequestBody(required = false) CancelRequest req) {
        return orders.cancelByCustomer(id, user.id(), req == null ? null : req.reason());
    }

    /** Fail hua refund admin dobara chala sakta hai. */
    @PostMapping("/{id}/retry-refund")
    @PreAuthorize("hasRole('ADMIN')")
    public OrderResponse retryRefund(@PathVariable Long id) {
        return orders.retryRefund(id);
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
}