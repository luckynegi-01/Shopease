package com.example.shop.controller;

import com.example.shop.security.AuthUser;
import com.example.shop.service.PaymentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class PaymentController {
    public record VerifyPayment(@NotBlank String razorpayOrderId, @NotBlank String razorpayPaymentId,
                                @NotBlank String signature) {}

    private final PaymentService payments;

    public PaymentController(PaymentService payments) {
        this.payments = payments;
    }

    @PostMapping("/orders/{id}/razorpay-order")
    public PaymentService.Checkout start(@PathVariable Long id, @AuthenticationPrincipal AuthUser user) {
        return payments.start(id, user.id());
    }

    @PostMapping("/orders/{id}/verify-payment")
    public Map<String, Object> verify(@PathVariable Long id, @AuthenticationPrincipal AuthUser user,
                                      @Valid @RequestBody VerifyPayment req) {
        payments.verify(id, user.id(), req.razorpayOrderId(), req.razorpayPaymentId(), req.signature());
        return Map.of("ok", true);
    }

    @PostMapping("/payments/webhook")
    public Map<String, Object> webhook(@RequestBody byte[] body,
                                       @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature) {
        payments.webhook(body, signature);
        return Map.of("ok", true);
    }
}