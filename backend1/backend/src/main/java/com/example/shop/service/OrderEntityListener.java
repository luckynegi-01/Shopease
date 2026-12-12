package com.example.shop.service;

import com.example.shop.entity.*;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostUpdate;
import org.springframework.context.ApplicationEventPublisher;

public class OrderEntityListener {
    private final ApplicationEventPublisher events;

    public OrderEntityListener(ApplicationEventPublisher events) {
        this.events = events;
    }

    @PostLoad
    public void remember(Order o) {
        o.setSeenStatus(o.getStatus());
        o.setSeenPayment(o.getPaymentStatus());
    }

    @PostUpdate
    public void detect(Order o) {
        boolean statusChanged = o.getSeenStatus() != null && o.getSeenStatus() != o.getStatus();
        boolean justPaid = o.getSeenPayment() == PaymentStatus.UNPAID && o.getPaymentStatus() == PaymentStatus.PAID;
        remember(o);
        String subject = null, message = null;
        if (o.getStatus() == OrderStatus.CANCELLED && (statusChanged || justPaid)) {
            subject = "cancelled";
            message = o.getRazorpayRefundId() != null
                    ? "Your order was cancelled and a refund has been started. It usually takes 5-7 working days."
                    : "Your order was cancelled.";
        } else if (justPaid) {
            subject = "confirmed";
            message = "We received your payment. Your order is confirmed.";
        } else if (statusChanged && o.getStatus() == OrderStatus.SHIPPED) {
            subject = "shipped";
            message = "Your order has been shipped.";
        } else if (statusChanged && o.getStatus() == OrderStatus.DELIVERED) {
            subject = "delivered";
            message = "Your order has been delivered. Thank you for shopping with us.";
        }
        if (subject != null) events.publishEvent(new OrderEmailSender.OrderChanged(o.getId(), subject, message));
    }
}