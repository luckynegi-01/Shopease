package com.example.shop.service;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;

import com.example.shop.repository.AddressRepository;
import com.example.shop.repository.OrderRepository;

/**
 * Order update ka WhatsApp message (Meta Cloud API, approved template).
 * Template body: "Hi {{1}}, your order #{{2}} {{3}}." Token/phone-id khali ho to kuch nahi bhejta.
 * Sirf un customers ko bhejo jinhone WhatsApp updates ke liye sahmati di ho.
 */
@Component
public class WhatsAppNotifier {
    private static final Logger log = LoggerFactory.getLogger(WhatsAppNotifier.class);

    private record Msg(String to, String name, String orderNo, String text) {}

    private final OrderRepository orders;
    private final AddressRepository addresses;
    private final TransactionTemplate tx;
    private final String token, phoneId, template;
    private final RestClient http = RestClient.create();

    public WhatsAppNotifier(OrderRepository orders, AddressRepository addresses, TransactionTemplate tx,
                            @Value("${app.whatsapp.token:}") String token,
                            @Value("${app.whatsapp.phone-id:}") String phoneId,
                            @Value("${app.whatsapp.template:order_update}") String template) {
        this.orders = orders;
        this.addresses = addresses;
        this.tx = tx;
        this.token = token.trim();
        this.phoneId = phoneId.trim();
        this.template = template.trim();
    }

    @Async
    @TransactionalEventListener
    public void on(OrderEvent e) {
        if (token.isEmpty() || phoneId.isEmpty()) return;
        try {
            Msg m = tx.execute(s -> build(e));
            if (m != null) send(m);
        } catch (Exception ex) {
            log.warn("WhatsApp for order {} not sent: {}", e.orderId(), ex.getMessage());
        }
    }

    private Msg build(OrderEvent e) {
        String text = switch (e.type()) {
            case PLACED -> "has been placed successfully";
            case CONFIRMED -> "has been confirmed by the seller";
            case SHIPPED -> "has been shipped";
            case DELIVERED -> "has been delivered";
            case CANCELLED -> "has been cancelled";
            case REFUND_PROCESSED -> "refund has been processed";
            case REFUND_FAILED -> "refund needs manual handling, our team will contact you";
        };
        return orders.findById(e.orderId()).map(o -> {
            String phone = digits(addresses.findByUserIdOrderByIdDesc(o.getUser().getId()).stream()
                    .map(a -> a.getPhone()).filter(p -> p != null && !p.isBlank()).findFirst().orElse(""));
            if (phone.length() == 10) phone = "91" + phone; // India default
            if (phone.length() < 11) return null;
            return new Msg(phone, o.getUser().getName(), String.valueOf(o.getId()), text);
        }).orElse(null);
    }

    private void send(Msg m) {
        List<Map<String, String>> params = List.of(
                Map.of("type", "text", "text", m.name()), Map.of("type", "text", "text", m.orderNo()),
                Map.of("type", "text", "text", m.text()));
        Map<String, Object> body = Map.of("messaging_product", "whatsapp", "to", m.to(), "type", "template",
                "template", Map.of("name", template, "language", Map.of("code", "en"),
                        "components", List.of(Map.of("type", "body", "parameters", params))));
        http.post().uri("https://graph.facebook.com/v21.0/{id}/messages", phoneId)
                .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                .body(body).retrieve().toBodilessEntity();
    }

    private static String digits(String s) { return s.replaceAll("\\D", ""); }
}
