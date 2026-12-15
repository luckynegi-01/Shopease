package com.example.shop.service;

import java.time.Duration;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.example.shop.repository.OrderRepository;

/** Jin online orders ka payment nahi aaya, unhe auto-cancel karke stock wapas karta hai. */
@Component
public class UnpaidOrderJob {
    private static final Logger log = LoggerFactory.getLogger(UnpaidOrderJob.class);

    private final OrderRepository orders;
    private final OrderService service;
    private final long minutes;

    public UnpaidOrderJob(OrderRepository orders, OrderService service,
                          @Value("${app.order.unpaid-expiry-minutes:30}") long minutes) {
        this.orders = orders;
        this.service = service;
        this.minutes = Math.max(10, minutes); // 10 min se kam nahi: payment gateway ko time chahiye
    }

    @Scheduled(fixedDelay = 300_000, initialDelay = 60_000)
    public void run() {
        for (Long id : orders.findExpiredUnpaidIds(Instant.now().minus(Duration.ofMinutes(minutes)))) {
            try {
                service.expireUnpaid(id); // har order apne transaction mein
                log.info("Order {} auto-cancelled: payment not completed", id);
            } catch (Exception e) {
                log.warn("Could not expire order {}: {}", id, e.getMessage());
            }
        }
    }
}
