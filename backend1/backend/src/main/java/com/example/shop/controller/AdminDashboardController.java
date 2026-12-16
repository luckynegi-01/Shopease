package com.example.shop.controller;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.entity.Order;
import com.example.shop.entity.OrderStatus;
import com.example.shop.entity.PaymentStatus;
import com.example.shop.entity.Product;
import com.example.shop.entity.Review;
import com.example.shop.entity.Role;
import com.example.shop.util.Money;

import jakarta.persistence.EntityManager;

/** Admin dashboard ke numbers: sales, orders, customers, chart, top products, low stock. Sirf admin dekh sakta hai. */
@RestController
@RequestMapping("/api/admin/dashboard")
@PreAuthorize("hasRole('ADMIN')")
public class AdminDashboardController {
    public record Stat(Object value, double change) {}
    public record Point(String date, BigDecimal sales, long orders) {}
    public record Top(Long id, String title, String imageUrl, long sold) {}
    public record Low(Long id, String title, int stock, String imageUrl) {}
    public record Recent(Long id, String customer, String store, BigDecimal amount, String status,
                         String paymentStatus, String date) {}
    public record Rev(Long id, Long productId, String product, String name, int rating, String comment, String date) {}
    public record Dashboard(int days, Stat sales, Stat orders, Stat customers, Stat pending, long lowStockCount,
                            List<Point> series, List<Top> topProducts, List<Low> lowStock,
                            List<Recent> recentOrders, List<Rev> recentReviews) {}

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private final EntityManager em;

    public AdminDashboardController(EntityManager em) {
        this.em = em;
    }

    /** Sale wahi gini jati hai jo paid ho aur cancel na ho (Reports wale rule jaisa). */
    private static boolean counted(Order o) {
        return o.getPaymentStatus() == PaymentStatus.PAID && o.getStatus() != OrderStatus.CANCELLED;
    }

    private static double pct(double cur, double prev) {
        if (prev == 0) return cur > 0 ? 100 : 0;
        return Math.round((cur - prev) / prev * 1000) / 10.0;
    }

    private List<Order> orders(Instant from, Instant to) {
        return em.createQuery("select o from Order o where o.createdAt >= :f and o.createdAt < :t", Order.class)
                .setParameter("f", from).setParameter("t", to).getResultList();
    }

    private long newCustomers(Instant from, Instant to) {
        return em.createQuery("select count(u) from User u where u.role = :r and u.createdAt >= :f and u.createdAt < :t", Long.class)
                .setParameter("r", Role.CUSTOMER).setParameter("f", from).setParameter("t", to).getSingleResult();
    }

    private static String day(Instant i) {
        return i == null ? "" : i.atZone(IST).toLocalDate().toString();
    }

    @GetMapping
    @Transactional(readOnly = true)
    public Dashboard dashboard(@RequestParam(defaultValue = "30") int days) {
        days = Math.min(Math.max(days, 1), 365);
        LocalDate today = LocalDate.now(IST);
        LocalDate startDay = today.minusDays(days - 1L);
        Instant to = today.plusDays(1).atStartOfDay(IST).toInstant();
        Instant from = startDay.atStartOfDay(IST).toInstant();
        Instant prevFrom = today.minusDays(2L * days - 1).atStartOfDay(IST).toInstant();

        List<Order> cur = orders(from, to), prev = orders(prevFrom, from);
        long curSales = cur.stream().filter(AdminDashboardController::counted).mapToLong(Order::getTotalPaise).sum();
        long prevSales = prev.stream().filter(AdminDashboardController::counted).mapToLong(Order::getTotalPaise).sum();
        long curPending = cur.stream().filter(o -> o.getStatus() == OrderStatus.PENDING).count();
        long prevPending = prev.stream().filter(o -> o.getStatus() == OrderStatus.PENDING).count();
        long pendingNow = em.createQuery("select count(o) from Order o where o.status = :s", Long.class)
                .setParameter("s", OrderStatus.PENDING).getSingleResult();
        long customersTotal = em.createQuery("select count(u) from User u where u.role = :r", Long.class)
                .setParameter("r", Role.CUSTOMER).getSingleResult();

        // roz ka sales aur orders (khali din 0 ke saath)
        Map<LocalDate, long[]> byDay = new TreeMap<>();
        for (LocalDate d = startDay; !d.isAfter(today); d = d.plusDays(1)) byDay.put(d, new long[2]);
        for (Order o : cur) {
            long[] b = byDay.get(o.getCreatedAt().atZone(IST).toLocalDate());
            if (b == null) continue;
            b[1]++;
            if (counted(o)) b[0] += o.getTotalPaise();
        }
        List<Point> series = new ArrayList<>();
        byDay.forEach((d, b) -> series.add(new Point(d.toString(), Money.toRupees(b[0]), b[1])));

        List<Top> top = em.createQuery("select i.product.id, i.title, min(i.product.imageUrl), sum(i.quantity) from OrderItem i"
                        + " where i.order.createdAt >= :f and i.order.createdAt < :t and i.order.paymentStatus = :paid"
                        + " and i.order.status <> :cx group by i.product.id, i.title order by sum(i.quantity) desc", Object[].class)
                .setParameter("f", from).setParameter("t", to)
                .setParameter("paid", PaymentStatus.PAID).setParameter("cx", OrderStatus.CANCELLED)
                .setMaxResults(5).getResultList().stream()
                .map(r -> new Top((Long) r[0], (String) r[1], (String) r[2], ((Number) r[3]).longValue())).toList();

        long lowCount = em.createQuery("select count(p) from Product p where p.active = true and p.stock <= 5", Long.class).getSingleResult();
        List<Low> low = em.createQuery("select p from Product p where p.active = true and p.stock <= 5 order by p.stock asc, p.id desc", Product.class)
                .setMaxResults(8).getResultList().stream()
                .map(p -> new Low(p.getId(), p.getTitle(), p.getStock(), p.getImageUrl())).toList();

        List<Recent> recent = em.createQuery("select o from Order o join fetch o.user join fetch o.store order by o.id desc", Order.class)
                .setMaxResults(6).getResultList().stream()
                .map(o -> new Recent(o.getId(), o.getUser().getName(), o.getStore().getName(), Money.toRupees(o.getTotalPaise()),
                        o.getStatus().name(), o.getPaymentStatus().name(), day(o.getCreatedAt()))).toList();

        return new Dashboard(days,
                new Stat(Money.toRupees(curSales), pct(curSales, prevSales)),
                new Stat(cur.size(), pct(cur.size(), prev.size())),
                new Stat(customersTotal, pct(newCustomers(from, to), newCustomers(prevFrom, from))),
                new Stat(pendingNow, pct(curPending, prevPending)),
                lowCount, series, top, low, recent, reviews(5));
    }

    @GetMapping("/reviews")
    @Transactional(readOnly = true)
    public List<Rev> allReviews() {
        return reviews(200);
    }

    private List<Rev> reviews(int max) {
        return em.createQuery("select r from Review r order by r.id desc", Review.class).setMaxResults(max).getResultList().stream()
                .map(r -> {
                    Product p = em.find(Product.class, r.getProductId());
                    return new Rev(r.getId(), r.getProductId(), p == null ? "(deleted product)" : p.getTitle(),
                            r.getName(), r.getRating(), r.getComment(), day(r.getCreatedAt()));
                }).toList();
    }
}