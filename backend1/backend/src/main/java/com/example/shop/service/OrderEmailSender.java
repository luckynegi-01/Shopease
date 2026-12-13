package com.example.shop.service;

import com.example.shop.entity.Order;
import com.example.shop.entity.PaymentStatus;
import com.example.shop.entity.User;
import com.example.shop.repository.OrderRepository;
import com.example.shop.service.OrderEmailTemplate.Audience;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Order emails Brevo se. Transaction commit hone ke baad, background thread mein. */
@Component
public class OrderEmailSender {
    private static final Logger log = LoggerFactory.getLogger(OrderEmailSender.class);
    private static final int ATTEMPTS = 3;

    private record Mail(String to, String name, OrderEmailTemplate.Content content) {}

    private final OrderRepository orders;
    private final TransactionTemplate tx;
    private final String apiKey, from, brand, frontendUrl, adminEmail;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ObjectMapper mapper = new ObjectMapper();

    public OrderEmailSender(OrderRepository orders, PlatformTransactionManager txManager,
                            @Value("${app.brevo.api-key:}") String apiKey,
                            @Value("${app.mail.from:}") String from,
                            @Value("${app.brand.name:ShopEase}") String brand,
                            @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl,
                            @Value("${app.admin.email:}") String adminEmail) {
        this.orders = orders;
        this.tx = new TransactionTemplate(txManager);
        this.tx.setReadOnly(true);
        this.apiKey = apiKey.trim();
        this.from = from.trim();
        this.brand = brand.isBlank() ? "ShopEase" : brand.trim();
        this.frontendUrl = frontendUrl.trim().replaceAll("/+$", "");
        this.adminEmail = adminEmail.trim();
    }

    @Async
    @TransactionalEventListener
    public void on(OrderEvent event) {
        if (apiKey.isEmpty() || from.isEmpty()) {
            log.warn("MAIL NOT CONFIGURED. {} email for order {} not sent", event.type(), event.orderId());
            return;
        }
        try {
            List<Mail> mails = tx.execute(s -> orders.findById(event.orderId())
                    .map(o -> build(o, event.type())).orElseGet(List::of));
            if (mails != null) mails.forEach(m -> send(m, event));
        } catch (Exception e) {
            log.error("Order email failed for order {}", event.orderId(), e);
        }
    }

    /** Kis event par kisko email jaye. */
    private List<Mail> build(Order o, OrderEvent.Type type) {
        List<OrderEmailTemplate.Line> lines = new ArrayList<>(o.getItems().stream()
                .map(i -> new OrderEmailTemplate.Line(i.getTitle(), i.getQuantity(), i.getPricePaise()))
                .toList());
        if (o.getShippingPaise() != null && o.getShippingPaise() > 0) {
            lines.add(new OrderEmailTemplate.Line("Shipping", 1, o.getShippingPaise()));
        }
        if (o.getDiscountPaise() != null && o.getDiscountPaise() > 0) {
            lines.add(new OrderEmailTemplate.Line("Coupon " + o.getCouponCode(), 1, -o.getDiscountPaise()));
        }
        OrderEmailTemplate.View view = new OrderEmailTemplate.View(o.getId(), o.getUser().getName(),
                o.getStore().getName(),
                lines,
                o.getTotalPaise(), o.getShippingAddress(), o.getPaymentStatus() == PaymentStatus.PAID,
                o.refundState(), o.getCancelReason());

        List<Mail> mails = new ArrayList<>();
        mails.add(mail(view, type, Audience.CUSTOMER, o.getUser().getEmail(), o.getUser().getName()));

        boolean newPaidOrder = type == OrderEvent.Type.CONFIRMED && (view.paid() || o.cod());
        boolean cancelledByCustomer = type == OrderEvent.Type.CANCELLED && view.cancelReason() != null
                && view.cancelReason().startsWith("Cancelled by customer");
        if (newPaidOrder || cancelledByCustomer) {
            User seller = o.getStore().getOwner();
            mails.add(mail(view, type, Audience.SELLER, seller.getEmail(), seller.getName()));
        }
        if (type == OrderEvent.Type.REFUND_FAILED && !adminEmail.isEmpty()) {
            mails.add(mail(view, type, Audience.ADMIN, adminEmail, "Admin"));
        }
        return mails;
    }

    private Mail mail(OrderEmailTemplate.View view, OrderEvent.Type type, Audience audience, String to, String name) {
        return new Mail(to, name, OrderEmailTemplate.render(view, type, audience, name, brand, frontendUrl));
    }

    /** Brevo busy ho (429/5xx) ya network toote to 3 baar koshish. */
    private void send(Mail m, OrderEvent event) {
        for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
            try {
                String body = mapper.writeValueAsString(Map.of(
                        "sender", Map.of("name", brand, "email", from),
                        "to", List.of(Map.of("email", m.to(), "name", m.name())),
                        "subject", m.content().subject(),
                        "htmlContent", m.content().html(),
                        "textContent", m.content().text()));
                HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.brevo.com/v3/smtp/email"))
                        .timeout(Duration.ofSeconds(20))
                        .header("api-key", apiKey)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body)).build();
                HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
                int code = res.statusCode();
                if (code / 100 == 2) {
                    log.info("{} email sent for order {}", event.type(), event.orderId());
                    return;
                }
                log.error("Order email failed (HTTP {}): {}", code, res.body());
                if (code != 429 && code < 500) return; // galat key/sender: dobara bhejne se fayda nahi
            } catch (IOException e) {
                log.error("Order email network error (attempt {}) for order {}", attempt, event.orderId(), e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            if (attempt < ATTEMPTS) {
                try {
                    Thread.sleep(2000L * attempt);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }
}
