package com.example.shop.controller;

import com.example.shop.entity.Order;
import com.example.shop.entity.OrderItem;
import com.example.shop.entity.Store;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.StoreRepository;
import com.example.shop.security.AuthUser;
import com.example.shop.util.Money;
import jakarta.persistence.EntityManager;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

/** Seller ki sales: paid orders, cancel aur return hataakar. Din India time ke. */
@RestController
public class AnalyticsController {
    public record Day(String date, BigDecimal sales, int orders) {}
    public record Best(String title, long quantity, BigDecimal sales) {}
    public record Analytics(BigDecimal sales, int orders, int customers, int repeatCustomers,
                            List<Day> daily, List<Best> bestSellers) {}

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private final StoreRepository stores;
    private final EntityManager em;

    public AnalyticsController(StoreRepository stores, EntityManager em) {
        this.stores = stores;
        this.em = em;
    }

    @GetMapping("/api/stores/{slug}/analytics")
    @Transactional(readOnly = true)
    public Analytics analytics(@PathVariable String slug, @AuthenticationPrincipal AuthUser user,
                               @RequestParam(defaultValue = "30") int days) {
        Store store = stores.findBySlug(slug)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Store not found"));
        if (!"ADMIN".equals(user.role()) && !store.getOwner().getId().equals(user.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This is not your store.");
        }
        int range = Math.min(Math.max(days, 1), 90);
        LocalDate start = LocalDate.now(IST).minusDays(range - 1);

        List<Order> all = em.createQuery("select o from Order o where o.store.id = :store"
                        + " and o.paymentStatus = com.example.shop.entity.PaymentStatus.PAID"
                        + " and o.status <> com.example.shop.entity.OrderStatus.CANCELLED"
                        + " and o.id not in (select r.orderId from ReturnRequest r"
                        + " where r.type = 'RETURN' and r.status = 'COMPLETED')", Order.class)
                .setParameter("store", store.getId()).getResultList();

        Map<LocalDate, long[]> daily = new LinkedHashMap<>(); // {paise, orders}
        for (int i = 0; i < range; i++) daily.put(start.plusDays(i), new long[2]);
        Map<Long, Integer> lifetime = new HashMap<>();
        all.forEach(o -> lifetime.merge(o.getUser().getId(), 1, Integer::sum));

        Set<Long> customers = new HashSet<>();
        Map<String, long[]> products = new HashMap<>(); // {quantity, paise}
        long total = 0;
        int count = 0;
        for (Order o : all) {
            long[] day = daily.get(o.getCreatedAt().atZone(IST).toLocalDate());
            if (day == null) continue;
            day[0] += o.getTotalPaise();
            day[1]++;
            total += o.getTotalPaise();
            count++;
            customers.add(o.getUser().getId());
            for (OrderItem item : o.getItems()) {
                long[] p = products.computeIfAbsent(item.getTitle(), k -> new long[2]);
                p[0] += item.getQuantity();
                p[1] += item.getPricePaise() * item.getQuantity();
            }
        }
        int repeat = (int) customers.stream().filter(id -> lifetime.get(id) > 1).count();
        return new Analytics(Money.toRupees(total), count, customers.size(), repeat,
                daily.entrySet().stream().map(e -> new Day(e.getKey().toString(),
                        Money.toRupees(e.getValue()[0]), (int) e.getValue()[1])).toList(),
                products.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue()[0], a.getValue()[0])).limit(10)
                        .map(e -> new Best(e.getKey(), e.getValue()[0], Money.toRupees(e.getValue()[1]))).toList());
    }
}
