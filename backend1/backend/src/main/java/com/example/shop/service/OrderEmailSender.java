package com.example.shop.service;

import com.example.shop.repository.OrderRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Component
public class OrderEmailSender {
    private static final Logger log = LoggerFactory.getLogger(OrderEmailSender.class);

    public record OrderChanged(Long orderId, String subject, String message) {}
    private record Mail(String to, String name, String subject, String text) {}

    private final OrderRepository orders;
    private final PlatformTransactionManager tx;
    private final String apiKey, from;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public OrderEmailSender(OrderRepository orders, PlatformTransactionManager tx,
                            @Value("${app.brevo.api-key:}") String apiKey,
                            @Value("${app.mail.from:}") String from) {
        this.orders = orders;
        this.tx = tx;
        this.apiKey = apiKey.trim();
        this.from = from.trim();
    }

    @Async
    @TransactionalEventListener
    public void send(OrderChanged e) {
        if (apiKey.isEmpty() || from.isEmpty()) return;
        try {
            Mail m = new TransactionTemplate(tx).execute(s -> orders.findById(e.orderId()).map(o -> {
                StringBuilder t = new StringBuilder("Hi " + o.getUser().getName() + ",\n\n" + e.message()
                        + "\n\nOrder #" + o.getId() + "\n");
                o.getItems().forEach(i -> t.append("- ").append(i.getTitle()).append(" x ").append(i.getQuantity()).append('\n'));
                t.append("Total: Rs. ").append(String.format("%.2f", o.getTotalPaise() / 100.0)).append("\n\n- Team ShopEase");
                return new Mail(o.getUser().getEmail(), o.getUser().getName(),
                        "Order #" + o.getId() + " " + e.subject(), t.toString());
            }).orElse(null));
            if (m == null) return;
            String body = new ObjectMapper().writeValueAsString(Map.of(
                    "sender", Map.of("name", "ShopEase", "email", from),
                    "to", List.of(Map.of("email", m.to(), "name", m.name())),
                    "subject", m.subject(), "textContent", m.text()));
            HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.brevo.com/v3/smtp/email"))
                    .timeout(Duration.ofSeconds(20))
                    .header("api-key", apiKey).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() / 100 != 2) log.error("Order email failed (HTTP {}): {}", res.statusCode(), res.body());
        } catch (Exception ex) {
            log.error("Order email failed for order {}", e.orderId(), ex);
        }
    }
}