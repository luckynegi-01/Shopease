package com.example.shop.service;

import com.example.shop.entity.Product;
import com.example.shop.entity.User;
import com.example.shop.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/** Har 15 minute: stock wapas aaya ya wishlist wala price kam hua to email. */
@Configuration
@EnableScheduling
public class ProductAlertJob {
    private static final Logger log = LoggerFactory.getLogger(ProductAlertJob.class);
    private static final int MAX_PER_RUN = 50; // Brevo ki daily limit bachane ke liye

    private final StockAlertRepository alerts;
    private final WishlistRepository wishlist;
    private final ProductRepository products;
    private final UserRepository users;
    private final String apiKey, from, brand, frontendUrl;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ObjectMapper mapper = new ObjectMapper();

    public ProductAlertJob(StockAlertRepository alerts, WishlistRepository wishlist, ProductRepository products,
                           UserRepository users,
                           @Value("${app.brevo.api-key:}") String apiKey,
                           @Value("${app.mail.from:}") String from,
                           @Value("${app.brand.name:ShopEase}") String brand,
                           @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.alerts = alerts;
        this.wishlist = wishlist;
        this.products = products;
        this.users = users;
        this.apiKey = apiKey.trim();
        this.from = from.trim();
        this.brand = brand.isBlank() ? "ShopEase" : brand.trim();
        this.frontendUrl = frontendUrl.trim().replaceAll("/+$", "");
    }

    @Scheduled(initialDelay = 60_000, fixedDelay = 900_000)
    public void run() {
        if (apiKey.isEmpty() || from.isEmpty()) return;
        int sent = 0;
        for (var a : alerts.findAll()) {
            if (sent >= MAX_PER_RUN) return;
            Product p = products.findByIdAndActiveTrue(a.getProductId()).orElse(null);
            if (p == null || p.getStock() <= 0) continue;
            // Email fail hua to alert rehta hai aur agli baar dobara koshish hoti hai
            if (send(a.getUserId(), p, "Back in stock: " + p.getTitle(), p.getTitle() + " is available again.")) {
                alerts.delete(a);
                sent++;
            }
        }
        for (var w : wishlist.findAll()) {
            if (sent >= MAX_PER_RUN) return;
            Product p = products.findByIdAndActiveTrue(w.getProductId()).orElse(null);
            if (p == null || p.getStock() <= 0 || p.getPricePaise() >= w.getPriceAtAddPaise()) continue;
            String price = OrderEmailTemplate.money(p.getPricePaise());
            if (send(w.getUserId(), p, "Price drop: " + p.getTitle(),
                    p.getTitle() + " from your wishlist is now " + price + ".")) {
                w.setPriceAtAddPaise(p.getPricePaise());
                wishlist.save(w);
                sent++;
            }
        }
    }

    private boolean send(Long userId, Product p, String subject, String message) {
        User u = users.findById(userId).orElse(null);
        if (u == null || u.blocked()) return false;
        try {
            String body = mapper.writeValueAsString(Map.of(
                    "sender", Map.of("name", brand, "email", from),
                    "to", List.of(Map.of("email", u.getEmail())),
                    "subject", subject,
                    "textContent", message + "\n\n" + frontendUrl + "/product/" + p.getId() + "\n\n- Team " + brand));
            HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.brevo.com/v3/smtp/email"))
                    .timeout(Duration.ofSeconds(20))
                    .header("api-key", apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            int code = http.send(req, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (code / 100 == 2) return true;
            log.error("Product alert email failed (HTTP {})", code);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.error("Product alert email failed", e);
        }
        return false;
    }
}
