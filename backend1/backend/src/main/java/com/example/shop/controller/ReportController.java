package com.example.shop.controller;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.entity.Order;
import com.example.shop.entity.OrderStatus;
import com.example.shop.entity.PaymentStatus;
import com.example.shop.exception.ApiException;
import com.example.shop.util.Money;

import jakarta.persistence.EntityManager;

/** Revenue, commission aur refunds ki report. Tareekh order banne ki, India time mein. */
@RestController
@RequestMapping("/api/admin/reports")
@PreAuthorize("hasRole('ADMIN')")
public class ReportController {
    public record Row(Long orderId, String date, String store, String status, String payment, BigDecimal total,
                      BigDecimal sale, BigDecimal commission, BigDecimal refunded, BigDecimal refundDue) {}

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private final EntityManager em;

    public ReportController(EntityManager em) {
        this.em = em;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<Row> report(@RequestParam String from, @RequestParam String to) {
        LocalDate start, end;
        try {
            start = LocalDate.parse(from);
            end = LocalDate.parse(to);
        } catch (java.time.format.DateTimeParseException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Choose both dates");
        }
        if (end.isBefore(start) || start.plusYears(1).isBefore(end)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Choose a range of up to one year");
        }
        Set<Long> returned = new HashSet<>(em.createQuery(
                "select r.orderId from ReturnRequest r where r.type = 'RETURN' and r.status = 'COMPLETED'",
                Long.class).getResultList());
        return em.createQuery("select o from Order o join fetch o.store where o.createdAt >= :from"
                        + " and o.createdAt < :to order by o.id", Order.class)
                .setParameter("from", start.atStartOfDay(IST).toInstant())
                .setParameter("to", end.plusDays(1).atStartOfDay(IST).toInstant())
                .getResultList().stream().map(o -> row(o, returned.contains(o.getId()))).toList();
    }

    private static Row row(Order o, boolean returned) {
        boolean paid = o.getPaymentStatus() == PaymentStatus.PAID;
        boolean sale = paid && !returned && o.getStatus() != OrderStatus.CANCELLED;
        String refund = o.refundState();
        // COD return ka paisa manually jata hai, isliye wo "due" mein dikhta hai
        boolean done = "PROCESSED".equals(refund);
        boolean due = !done && (refund != null || (returned && paid));
        long total = o.getTotalPaise();
        return new Row(o.getId(), o.getCreatedAt().atZone(IST).toLocalDate().toString(), o.getStore().getName(),
                returned ? "RETURNED" : o.getStatus().name(), o.cod() ? "COD" : "ONLINE", Money.toRupees(total),
                Money.toRupees(sale ? total : 0), Money.toRupees(sale ? o.commission() : 0),
                Money.toRupees(done ? total : 0), Money.toRupees(due ? total : 0));
    }
}
