package com.example.shop.controller;

import com.example.shop.entity.*;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.PayoutRepository;
import com.example.shop.repository.StoreRepository;
import com.example.shop.security.AuthUser;
import com.example.shop.util.Money;
import jakarta.persistence.EntityManager;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/payouts/{storeId}")
public class PayoutController {
    public record Row(Long orderId, BigDecimal total, BigDecimal commission, BigDecimal amount, String state,
                      Instant date, String reference) {}
    public record Summary(BigDecimal commission, BigDecimal waiting, BigDecimal ready, BigDecimal paid, List<Row> rows) {}
    public record PayRequest(@NotBlank @Size(max = 80) String reference, @NotNull BigDecimal expected) {}

    private final StoreRepository stores;
    private final PayoutRepository payouts;
    private final EntityManager em;

    public PayoutController(StoreRepository stores, PayoutRepository payouts, EntityManager em) {
        this.stores = stores;
        this.payouts = payouts;
        this.em = em;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public Summary get(@PathVariable Long storeId, @AuthenticationPrincipal AuthUser user) {
        Store s = stores.findById(storeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Store not found"));
        if (!"ADMIN".equals(user.role()) && !s.getOwner().getId().equals(user.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This is not your store.");
        }
        return summary(storeId);
    }

    /** Admin bank transfer karne ke baad saare READY orders ko paid mark karta hai. */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void markPaid(@PathVariable Long storeId, @Valid @RequestBody PayRequest req) {
        Summary now = summary(storeId);
        // Screen par dikha amount badal gaya ho to kuch mark nahi hota
        if (now.ready().signum() <= 0 || now.ready().compareTo(req.expected()) != 0) {
            throw new ApiException(HttpStatus.CONFLICT, "The amount has changed. Reload and check again.");
        }
        for (Row row : now.rows()) {
            if (!row.state().equals("READY")) continue;
            Payout p = new Payout();
            p.setOrderId(row.orderId());
            p.setAmountPaise(row.amount().movePointRight(2).longValue());
            p.setReference(req.reference().trim());
            payouts.save(p);
        }
    }

    private Summary summary(Long storeId) {
        Map<Long, String> returns = new HashMap<>();
        em.createQuery("select r from ReturnRequest r where r.status <> 'REJECTED'", ReturnRequest.class)
                .getResultList().forEach(r -> returns.put(r.getOrderId(),
                        !r.getStatus().equals("COMPLETED") ? "ON_HOLD" : r.getType().equals("RETURN") ? "RETURNED" : null));
        List<Row> rows = new ArrayList<>();
        long commission = 0, waiting = 0, ready = 0, paid = 0;
        for (Order o : em.createQuery("select o from Order o where o.store.id = :store order by o.id desc", Order.class)
                .setParameter("store", storeId).getResultList()) {
            Payout done = payouts.findByOrderId(o.getId()).orElse(null);
            String back = returns.get(o.getId());
            if (done == null && (o.getStatus() == OrderStatus.CANCELLED || "RETURNED".equals(back)
                    || (o.getPaymentStatus() != PaymentStatus.PAID && !o.cod()))) continue;
            long amount = done != null ? done.getAmountPaise() : o.getTotalPaise() - o.commission();
            // Return ka 7 din ka time khatam hone ke baad paisa ready hota hai
            Instant due = o.getDeliveredAt() == null ? null : o.getDeliveredAt().plus(Duration.ofDays(7));
            String state = done != null ? "PAID"
                    : "ON_HOLD".equals(back) ? "ON_HOLD"
                    : o.getStatus() == OrderStatus.DELIVERED && (due == null || due.isBefore(Instant.now())) ? "READY"
                    : "WAITING";
            commission += o.commission();
            if (state.equals("PAID")) paid += amount;
            else if (state.equals("READY")) ready += amount;
            else waiting += amount;
            rows.add(new Row(o.getId(), Money.toRupees(o.getTotalPaise()), Money.toRupees(o.commission()),
                    Money.toRupees(amount), state, done != null ? done.getPaidAt() : due,
                    done != null ? done.getReference() : null));
        }
        return new Summary(Money.toRupees(commission), Money.toRupees(waiting), Money.toRupees(ready),
                Money.toRupees(paid), rows);
    }
}
