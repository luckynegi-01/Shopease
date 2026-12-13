package com.example.shop.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders", indexes = {
        @Index(columnList = "razorpayOrderId"), @Index(columnList = "razorpayPaymentId") })
@Getter @Setter @NoArgsConstructor
public class Order {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "store_id")
    private Store store;
    @Column(nullable = false)
    private long totalPaise;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status = OrderStatus.PENDING;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus paymentStatus = PaymentStatus.UNPAID;
    @Column(nullable = false, length = 1000)
    private String shippingAddress;
    private String razorpayOrderId;
    private String razorpayPaymentId;
    private String razorpayRefundId;
    // Refund tracking: PENDING, PROCESSED ya FAILED (String rakha hai taaki DB column baad mein na toote)
    private String refundStatus;
    private Long shippingPaise;
    private Long discountPaise;
    private String couponCode;
    private Instant shippedAt;
    private Instant deliveredAt;
    @Column(length = 60)
    private String courierName;
    @Column(length = 500)
    private String trackingUrl;
    private String paymentMethod; // "COD" ya khali (online)

    public boolean cod() { return "COD".equals(paymentMethod); }
    private Instant refundedAt;
    @Column(length = 400)
    private String cancelReason;
    private Long commissionPaise;
    private Instant createdAt = Instant.now();
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    @PrePersist
    void setFee() { if (commissionPaise == null) commissionPaise = totalPaise / 10; }

    public long commission() { return commissionPaise != null ? commissionPaise : totalPaise / 10; }

    /** Refund ki haalat. Purane orders (jinme refundStatus khali hai) ke liye bhi sahi jawab deta hai. */
    public String refundState() {
        if (refundStatus != null) return refundStatus;
        if (razorpayRefundId != null) return "PENDING";
        return status == OrderStatus.CANCELLED && paymentStatus == PaymentStatus.PAID ? "FAILED" : null;
    }
}