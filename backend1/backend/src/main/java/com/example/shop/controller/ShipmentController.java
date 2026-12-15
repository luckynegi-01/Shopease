package com.example.shop.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.entity.Order;
import com.example.shop.entity.OrderStatus;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.OrderRepository;
import com.example.shop.security.AuthUser;
import com.example.shop.service.ShiprocketService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** AWB save karna (seller) aur live tracking dekhna (customer / seller). */
@RestController
@RequestMapping("/api/orders/{id}/shipment")
public class ShipmentController {
    public record AwbRequest(@NotBlank @Pattern(regexp = "[A-Za-z0-9]{6,30}", message = "Enter a valid AWB number") String awb) {}
    public record View(String awb, boolean liveEnabled, ShiprocketService.Live live) {}

    private final OrderRepository orders;
    private final ShiprocketService shiprocket;
    private final TransactionTemplate tx;

    public ShipmentController(OrderRepository orders, ShiprocketService shiprocket, TransactionTemplate tx) {
        this.orders = orders;
        this.shiprocket = shiprocket;
        this.tx = tx;
    }

    @GetMapping
    public View get(@PathVariable Long id, @AuthenticationPrincipal AuthUser user) {
        String awb = tx.execute(s -> orders.findById(id)
                .filter(o -> o.getUser().getId().equals(user.id()) || manages(o, user))
                .orElseThrow(ShipmentController::notFound).getAwbCode());
        // Shiprocket call transaction ke bahar: DB connection us dauran band nahi rehta
        return new View(awb, shiprocket.enabled(), shiprocket.track(awb));
    }

    @PutMapping
    public View save(@PathVariable Long id, @AuthenticationPrincipal AuthUser user, @Valid @RequestBody AwbRequest req) {
        String awb = tx.execute(s -> {
            Order o = orders.findWithLockById(id).filter(x -> manages(x, user)).orElseThrow(ShipmentController::notFound);
            if (o.getStatus() == OrderStatus.CANCELLED) throw new ApiException(HttpStatus.CONFLICT, "This order is cancelled");
            o.setAwbCode(req.awb().trim().toUpperCase());
            return o.getAwbCode();
        });
        return new View(awb, shiprocket.enabled(), null);
    }

    private static boolean manages(Order o, AuthUser user) {
        return "ADMIN".equals(user.role()) || o.getStore().getOwner().getId().equals(user.id());
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Order not found");
    }
}
