package com.example.shop.controller;

import com.example.shop.entity.Order;
import com.example.shop.entity.OrderStatus;
import com.example.shop.entity.ReturnRequest;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.OrderRepository;
import com.example.shop.repository.ReturnRequestRepository;
import com.example.shop.security.AuthUser;
import com.example.shop.service.OrderEvent;
import com.example.shop.service.PaymentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.Instant;

@RestController
@RequestMapping("/api/orders/{id}/return")
public class ReturnController {
    private static final Duration WINDOW = Duration.ofDays(7);

    public record NewRequest(@NotNull @Pattern(regexp = "RETURN|REPLACEMENT") String type,
            @NotBlank @Size(min = 10, max = 500, message = "Describe the problem in 10 to 500 characters") String reason) {}
    public record Decision(@NotNull @Pattern(regexp = "APPROVED|REJECTED|COMPLETED") String status,
            @Size(max = 300) String note) {}
    public record View(boolean eligible, boolean cod, ReturnRequest request) {}

    private final OrderRepository orders;
    private final ReturnRequestRepository returns;
    private final PaymentService payments;
    private final ApplicationEventPublisher events;

    public ReturnController(OrderRepository orders, ReturnRequestRepository returns, PaymentService payments,
                            ApplicationEventPublisher events) {
        this.orders = orders;
        this.returns = returns;
        this.payments = payments;
        this.events = events;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public View get(@PathVariable Long id, @AuthenticationPrincipal AuthUser user) {
        Order o = orders.findById(id).filter(x -> buyer(x, user) || manages(x, user))
                .orElseThrow(ReturnController::notFound);
        return view(o, returns.findByOrderId(id).orElse(null));
    }

    @PostMapping
    @Transactional
    public View create(@PathVariable Long id, @AuthenticationPrincipal AuthUser user,
                       @Valid @RequestBody NewRequest req) {
        // Order lock: double click se do requests na banein
        Order o = orders.findWithLockById(id).filter(x -> buyer(x, user)).orElseThrow(ReturnController::notFound);
        if (!inWindow(o) || returns.findByOrderId(id).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Return is allowed once, within 7 days of delivery");
        }
        ReturnRequest r = new ReturnRequest();
        r.setOrderId(id);
        r.setType(req.type());
        r.setReason(req.reason().trim());
        r.setStatus("REQUESTED");
        return view(o, returns.save(r));
    }

    /** REQUESTED -> APPROVED/REJECTED, APPROVED -> COMPLETED (saaman wapas milne ke baad). */
    @PatchMapping
    @Transactional
    public View decide(@PathVariable Long id, @AuthenticationPrincipal AuthUser user,
                       @Valid @RequestBody Decision req) {
        Order o = orders.findWithLockById(id).filter(x -> manages(x, user)).orElseThrow(ReturnController::notFound);
        ReturnRequest r = returns.findByOrderId(id).orElseThrow(ReturnController::notFound);
        boolean complete = req.status().equals("COMPLETED");
        if (!r.getStatus().equals(complete ? "APPROVED" : "REQUESTED")) {
            throw new ApiException(HttpStatus.CONFLICT, "This request is already " + r.getStatus());
        }
        // Refund fail hua to exception -> request APPROVED hi rahegi, dobara try kar sakte hain
        if (complete && r.getType().equals("RETURN") && !o.cod()) {
            payments.refund(o);
            if ("PROCESSED".equals(o.getRefundStatus())) {
                events.publishEvent(new OrderEvent(id, OrderEvent.Type.REFUND_PROCESSED));
            }
        }
        r.setStatus(req.status());
        if (req.note() != null && !req.note().isBlank()) r.setNote(req.note().trim());
        return view(o, r);
    }

    private static boolean inWindow(Order o) {
        return o.getStatus() == OrderStatus.DELIVERED && o.getDeliveredAt() != null
                && Instant.now().isBefore(o.getDeliveredAt().plus(WINDOW));
    }

    private static View view(Order o, ReturnRequest r) {
        return new View(r == null && inWindow(o), o.cod(), r);
    }

    private static boolean buyer(Order o, AuthUser user) {
        return o.getUser().getId().equals(user.id());
    }

    private static boolean manages(Order o, AuthUser user) {
        return "ADMIN".equals(user.role()) || o.getStore().getOwner().getId().equals(user.id());
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Not found");
    }
}
