package com.example.shop.service;

import com.example.shop.entity.*;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.OrderRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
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
import java.time.Instant;
import java.util.*;

@Service
public class PaymentService {
    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    private final OrderRepository orders;
    private final ApplicationEventPublisher events;
    private final com.example.shop.repository.PaymentFailureRepository failures;
    private final String keyId, keySecret, webhookSecret;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ObjectMapper mapper = new ObjectMapper();

    public record Checkout(String keyId, String razorpayOrderId, long amount) {}

    public PaymentService(OrderRepository orders, ApplicationEventPublisher events,
                          com.example.shop.repository.PaymentFailureRepository failures,
                          @Value("${app.razorpay.key-id:}") String keyId,
                          @Value("${app.razorpay.key-secret:}") String keySecret,
                          @Value("${app.razorpay.webhook-secret:}") String webhookSecret) {
        this.orders = orders;
        this.events = events;
        this.failures = failures;
        this.keyId = keyId.trim();
        this.keySecret = keySecret.trim();
        this.webhookSecret = webhookSecret.trim();
    }

    @Transactional
    public Checkout start(Long orderId, Long userId) {
        Order o = own(orderId, userId);
        if (o.cod()) throw new ApiException(HttpStatus.CONFLICT, "This is a Cash on Delivery order");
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
            String event = root.path("event").asText();
            if (event.equals("payment.failed")) {
                recordFailure(root.at("/payload/payment/entity"));
                return;
            }
            if (event.equals("refund.processed") || event.equals("refund.failed")) {
                refundUpdate(root.at("/payload/refund/entity"), event.equals("refund.processed"));
                return;
            }
            if (!event.equals("order.paid")) return;
            String rzpOrderId = root.at("/payload/order/entity/id").asText();
            String paymentId = root.at("/payload/payment/entity/id").asText();
            orders.findWithLockByRazorpayOrderId(rzpOrderId).ifPresent(o -> markPaid(o, paymentId));
        } catch (java.io.IOException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid webhook body");
        }
    }

    private void refundUpdate(JsonNode refund, boolean processed) {
        String refundId = refund.path("id").asText();
        String paymentId = refund.path("payment_id").asText();
        if (refundId.isEmpty() || paymentId.isEmpty()) return;
        orders.findIdByRazorpayPaymentId(paymentId).flatMap(orders::findWithLockById).ifPresent(o -> {
            // Dashboard se kiya gaya partial refund order ko "refunded" nahi banata
            if (refund.path("amount").asLong() < o.getTotalPaise()) return;
            if ("PROCESSED".equals(o.getRefundStatus())) return; // webhook dobara aaya
            if (!processed) {
                // Kisi purane refund ka der se aaya "failed", ya wahi webhook dobara
                if (o.getRazorpayRefundId() != null && !refundId.equals(o.getRazorpayRefundId())) return;
                if ("FAILED".equals(o.getRefundStatus())) return;
            }
            o.setRazorpayRefundId(refundId);
            o.setRefundStatus(processed ? "PROCESSED" : "FAILED");
            if (processed) o.setRefundedAt(Instant.now());
            events.publishEvent(new OrderEvent(o.getId(),
                    processed ? OrderEvent.Type.REFUND_PROCESSED : OrderEvent.Type.REFUND_FAILED));
        });
    }

    private void recordFailure(JsonNode payment) {
        String paymentId = payment.path("id").asText();
        String orderId = payment.path("order_id").asText();
        if (paymentId.isEmpty() || orderId.isEmpty()) return;
        orders.findWithLockByRazorpayOrderId(orderId).ifPresent(o -> {
            if (failures.existsByPaymentId(paymentId)) return;
            var failure = new com.example.shop.entity.PaymentFailure();
            failure.setPaymentId(paymentId);
            failure.setUserId(o.getUser().getId());
            failures.save(failure);
        });
    }

    private Order own(Long id, Long userId) {
        return orders.findWithLockById(id).filter(x -> x.getUser().getId().equals(userId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
    }

    private void markPaid(Order o, String paymentId) {
        if (o.getPaymentStatus() == PaymentStatus.PAID) return;
        o.setPaymentStatus(PaymentStatus.PAID);
        o.setRazorpayPaymentId(paymentId);
        if (o.getStatus() != OrderStatus.CANCELLED) {
            if (o.getStatus() == OrderStatus.PENDING) o.setStatus(OrderStatus.CONFIRMED);
            events.publishEvent(new OrderEvent(o.getId(), OrderEvent.Type.CONFIRMED));
            return;
        }
        // Cancel hone ke baad payment aayi (customer ka checkout window khula tha) -> turant refund
        try {
            refund(o);
        } catch (ApiException e) {
            o.setRefundStatus("FAILED");
            log.error("REFUND NEEDED (auto refund failed): cancelled order {} was paid", o.getId());
        }
        events.publishEvent(new OrderEvent(o.getId(), OrderEvent.Type.CANCELLED));
        if ("FAILED".equals(o.getRefundStatus())) {
            events.publishEvent(new OrderEvent(o.getId(), OrderEvent.Type.REFUND_FAILED));
        }
    }

    /**
     * Razorpay par poora refund. Idempotency key ki wajah se timeout ya DB rollback ke baad dobara
     * call karne par bhi paisa do baar wapas nahi jata.
     * Fail hone par ApiException throw karta hai, taaki caller ka transaction rollback ho.
     */
    public void refund(Order o) {
        if (o.getPaymentStatus() != PaymentStatus.PAID) return;
        String previous = o.getRazorpayRefundId();
        if (previous != null && !"FAILED".equals(o.getRefundStatus())) return;
        if (keyId.isEmpty() || keySecret.isEmpty() || o.getRazorpayPaymentId() == null) {
            log.error("Refund impossible for order {} (keys or payment id missing)", o.getId());
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Refund could not be started. Please try again.");
        }
        String key = "refund_" + o.getRazorpayPaymentId();
        if (previous != null) key += "_" + previous.substring(Math.max(0, previous.length() - 6));
        try {
            String auth = Base64.getEncoder().encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));
            String json = mapper.writeValueAsString(new TreeMap<>(Map.of(
                    "amount", o.getTotalPaise(), "speed", "normal", "receipt", key)));
            HttpRequest req = HttpRequest.newBuilder(
                            URI.create("https://api.razorpay.com/v1/payments/" + o.getRazorpayPaymentId() + "/refund"))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Basic " + auth)
                    .header("Content-Type", "application/json")
                    .header("X-Refund-Idempotency", key)
                    .POST(HttpRequest.BodyPublishers.ofString(json)).build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() / 100 == 2) {
                JsonNode body = mapper.readTree(res.body());
                String status = switch (body.path("status").asText()) {
                    case "processed" -> "PROCESSED";
                    case "failed" -> "FAILED";
                    default -> "PENDING";
                };
                o.setRazorpayRefundId(body.path("id").asText());
                o.setRefundStatus(status);
                if (status.equals("PROCESSED")) o.setRefundedAt(Instant.now());
                log.info("Refund created for order {}: {} ({})", o.getId(), o.getRazorpayRefundId(), status);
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