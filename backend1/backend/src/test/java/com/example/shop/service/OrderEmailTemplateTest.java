package com.example.shop.service;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

class OrderEmailTemplateTest {
    private static OrderEmailTemplate.View view(boolean paid, String refundState) {
        return new OrderEmailTemplate.View(7, "Asha", "Demo Store",
                List.of(new OrderEmailTemplate.Line("<b>Shoes</b>", 2, 50_000)),
                100_000, "12 MG Road, Bhopal", paid, refundState, null);
    }

    private static OrderEmailTemplate.Content cancelled(OrderEmailTemplate.View v) {
        return OrderEmailTemplate.render(v, OrderEvent.Type.CANCELLED, OrderEmailTemplate.Audience.CUSTOMER,
                "Asha", "ShopEase", "https://shop.example");
    }

    @Test
    void escapesUserContentAndLinksToOrders() {
        String html = cancelled(view(false, null)).html();
        assertFalse(html.contains("<b>Shoes</b>"));
        assertTrue(html.contains("&lt;b&gt;Shoes&lt;/b&gt;"));
        assertTrue(html.contains("https://shop.example/dashboard/orders"));
    }

    @Test
    void mentionsRefundOnlyWhenOrderWasPaid() {
        assertFalse(cancelled(view(false, null)).text().contains("refund"));
        assertTrue(cancelled(view(true, "PENDING")).text().contains("refund of \u20B91,000.00"));
    }

    @Test
    void everyEventRenders() {
        for (OrderEvent.Type type : OrderEvent.Type.values()) {
            var content = OrderEmailTemplate.render(view(true, "PENDING"), type,
                    OrderEmailTemplate.Audience.CUSTOMER, "Asha", "ShopEase", "https://shop.example");
            assertTrue(content.subject().contains("#7"), type.name());
        }
    }
}
