package com.example.shop.controller;

import com.example.shop.entity.Order;
import com.example.shop.entity.OrderStatus;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.OrderRepository;
import com.example.shop.security.AuthUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;

@RestController
@RequestMapping("/api/orders/{id}/tracking")
public class TrackingController {
    public record Tracking(String status, Instant placedAt, Instant shippedAt, Instant deliveredAt,
                           String courierName, String trackingUrl) {}
    public record CourierRequest(@NotBlank @Size(max = 60) String courierName,
            @NotNull @Size(max = 500) @Pattern(regexp = "https://\\S+", message = "Tracking link must start with https://") String trackingUrl) {}

    private final OrderRepository orders;

    public TrackingController(OrderRepository orders) {
        this.orders = orders;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public Tracking get(@PathVariable Long id, @AuthenticationPrincipal AuthUser user) {
        Order o = orders.findById(id).filter(x -> x.getUser().getId().equals(user.id()) || manages(x, user))
                .orElseThrow(TrackingController::notFound);
        return view(o);
    }

    /** Sirf us store ka seller ya admin. */
    @PutMapping
    @Transactional
    public Tracking save(@PathVariable Long id, @AuthenticationPrincipal AuthUser user,
                         @Valid @RequestBody CourierRequest req) {
        Order o = orders.findWithLockById(id).filter(x -> manages(x, user))
                .orElseThrow(TrackingController::notFound);
        if (o.getStatus() == OrderStatus.CANCELLED) {
            throw new ApiException(HttpStatus.CONFLICT, "This order is cancelled");
        }
        o.setCourierName(req.courierName().trim());
        o.setTrackingUrl(req.trackingUrl().trim());
        return view(o);
    }

    private static boolean manages(Order o, AuthUser user) {
        return "ADMIN".equals(user.role()) || o.getStore().getOwner().getId().equals(user.id());
    }

    private static Tracking view(Order o) {
        return new Tracking(o.getStatus().name(), o.getCreatedAt(), o.getShippedAt(), o.getDeliveredAt(),
                o.getCourierName(), o.getTrackingUrl());
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Order not found");
    }
}
