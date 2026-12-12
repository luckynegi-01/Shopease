package com.example.shop.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders")
@EntityListeners(com.example.shop.service.OrderEntityListener.class)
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
    private Long commissionPaise;
    private Instant createdAt = Instant.now();
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    // Email ke liye purani value (database me save nahi hoti)
    @Transient private OrderStatus seenStatus;
    @Transient private PaymentStatus seenPayment;

    @PrePersist
    void setFee() { commissionPaise = totalPaise / 10; }

    public long commission() { return commissionPaise != null ? commissionPaise : totalPaise / 10; }
}