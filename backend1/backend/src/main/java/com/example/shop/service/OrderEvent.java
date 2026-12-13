package com.example.shop.service;

/** Order mein kuch hua. Email transaction commit hone ke baad hi jata hai (OrderEmailSender). */
public record OrderEvent(Long orderId, Type type) {
    public enum Type { PLACED, CONFIRMED, SHIPPED, DELIVERED, CANCELLED, REFUND_PROCESSED, REFUND_FAILED }
}
