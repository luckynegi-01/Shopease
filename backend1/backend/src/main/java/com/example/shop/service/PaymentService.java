package com.example.shop.service;

import com.example.shop.entity.*;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.OrderRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;

@Service
public class PaymentService {
    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    private final OrderRepository orders;
    private final String keyId, keySecret, webhookSecret;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ObjectMapper mapper = new ObjectMapper();

    public record Checkout(String keyId, String razorpayOrderId, long amount) {}

    public PaymentService(OrderRepository orders,
                          @Value("${app.razorpay.key-id:}") String keyId,
                          @Value("${app.razorpay.key-secret:}") String keySecret,
                          @Value("${app.razorpay.webhook-secret:}") String webhookSecret) {
        this.orders = orders;
        this.keyId = keyId.trim();
        this.keySecret = keySecret.trim();
        this.webhookSecret = webhookSecret.trim();
    }

    @Transactional
    public Checkout start(Long orderId, Long userId) {
        Order o = own(orderId, userId);
        if (o.getStatus() == OrderStatus.CANCELLED || o.getPaymentStatus() == PaymentStatus.PAID) {
            throw new ApiException(HttpStatus.CONFLICT, "This order cannot be paid");
        }
        if (keyId.isEmpty() || keySecret.isEmpty()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Payments are not configured");
        }
        if (o.getRazorpayOrderId() == null) o.setRazorpayOrderId(createRazorpayOrder(o));
        return new Checkout(keyId, o.getRazorpayOrderId(), o.getTotalPaise());
    }

    @Transactional
    public void verify(Long orderId, Long userId, String rzpOrderId, String paymentId, String signature) {
        Order o = own(orderId, userId);
        if (keySecret.isEmpty() || !rzpOrderId.equals(o.getRazorpayOrderId())
                || !valid((rzpOrderId + "|" + paymentId).getBytes(StandardCharsets.UTF_8), keySecret, signature)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Payment verification failed");
        }
        markPaid(o, paymentId);
    }

    @Transactional
    public void webhook(byte[] body, String signature) {
        if (webhookSecret.isEmpty() || !valid(body, webhookSecret, signature)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid webhook signature");
        }
        try {
            JsonNode root = mapper.readTree(body);
            if (!"order.paid".equals(root.path("event").asText())) return;
            String rzpOrderId = root.at("/payload/order/entity/id").asText();
            String paymentId = root.at("/payload/payment/entity/id").asText();
            orders.findWithLockByRazorpayOrderId(rzpOrderId).ifPresent(o -> markPaid(o, paymentId));
        } catch (java.io.IOException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid webhook body");
        }
    }

    private Order own(Long id, Long userId) {
        return orders.findWithLockById(id).filter(x -> x.getUser().getId().equals(userId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
    }

    private void markPaid(Order o, String paymentId) {
        if (o.getPaymentStatus() == PaymentStatus.PAID) return;
        o.setPaymentStatus(PaymentStatus.PAID);
        o.setRazorpayPaymentId(paymentId);
        if (o.getStatus() == OrderStatus.PENDING) o.setStatus(OrderStatus.CONFIRMED);
        if (o.getStatus() == OrderStatus.CANCELLED) {
            // Cancel hone ke baad payment aayi (customer ka checkout window khula tha) -> turant refund
            try {
                refund(o);
            } catch (ApiException e) {
                log.error("REFUND NEEDED (auto refund failed): cancelled order {} was paid - refund manually in Razorpay dashboard", o.getId());
            }
        }
    }

    /**
     * Razorpay par poora refund. Dobara call karne par (refundId already set) kuch nahi karta.
     * Fail hone par ApiException throw karta hai, taaki caller ka transaction rollback ho.
     */
    public void refund(Order o) {
        if (o.getPaymentStatus() != PaymentStatus.PAID || o.getRazorpayRefundId() != null) return;
        if (keyId.isEmpty() || keySecret.isEmpty() || o.getRazorpayPaymentId() == null) {
            log.error("Refund impossible for order {} (keys or payment id missing)", o.getId());
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Refund could not be started. Please try again.");
        }
        try {
            String auth = Base64.getEncoder().encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));
            String json = mapper.writeValueAsString(Map.of(
                    "amount", o.getTotalPaise(), "speed", "normal", "receipt", "refund_order_" + o.getId()));
            HttpRequest req = HttpRequest.newBuilder(
                            URI.create("https://api.razorpay.com/v1/payments/" + o.getRazorpayPaymentId() + "/refund"))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Basic " + auth)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json)).build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() / 100 == 2) {
                o.setRazorpayRefundId(mapper.readTree(res.body()).path("id").asText());
                log.info("Refund created for order {}: {}", o.getId(), o.getRazorpayRefundId());
                return;
            }
            log.error("Razorpay refund failed for order {} (HTTP {}): {}", o.getId(), res.statusCode(), res.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("Razorpay refund interrupted for order {}", o.getId(), e);
        } catch (Exception e) {
            log.error("Razorpay refund failed for order {}", o.getId(), e);
        }
        throw new ApiException(HttpStatus.BAD_GATEWAY, "Refund failed, so the order was not cancelled. Please try again.");
    }

    private String createRazorpayOrder(Order o) {
        try {
            String auth = Base64.getEncoder().encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));
            String json = mapper.writeValueAsString(Map.of(
                    "amount", o.getTotalPaise(), "currency", "INR", "receipt", "order_" + o.getId()));
            HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.razorpay.com/v1/orders"))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Basic " + auth)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json)).build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() / 100 == 2) return mapper.readTree(res.body()).path("id").asText();
            log.error("Razorpay order failed (HTTP {}): {}", res.statusCode(), res.body());
        } catch (Exception e) {
            log.error("Razorpay order failed", e);
        }
        throw new ApiException(HttpStatus.BAD_GATEWAY, "Could not start payment. Please try again.");
    }

    private static boolean valid(byte[] data, String secret, String signature) {
        if (signature == null) return false;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = HexFormat.of().formatHex(mac.doFinal(data)).getBytes(StandardCharsets.UTF_8);
            return MessageDigest.isEqual(expected, signature.getBytes(StandardCharsets.UTF_8));
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}