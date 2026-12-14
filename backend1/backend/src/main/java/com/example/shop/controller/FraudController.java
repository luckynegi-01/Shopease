package com.example.shop.controller;

import com.example.shop.entity.User;
import jakarta.persistence.EntityManager;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

/** Pichle 30 din ke shak wale customers. Sirf jaankari deta hai, block karna admin ka faisla hai. */
@RestController
public class FraudController {
    private static final long CANCEL_LIMIT = 3, FAILURE_LIMIT = 5;

    public record Flag(Long userId, String email, long cancelled, long failedPayments, boolean blocked) {}

    private final EntityManager em;

    public FraudController(EntityManager em) {
        this.em = em;
    }

    @GetMapping("/api/admin/fraud")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public List<Flag> flags() {
        Instant since = Instant.now().minus(Duration.ofDays(30));
        Map<Long, Long> cancelled = counts("select o.user.id, count(o) from Order o where o.createdAt >= :since"
                + " and o.cancelReason like 'Cancelled by customer%' group by o.user.id", since);
        Map<Long, Long> failed = counts("select f.userId, count(f) from PaymentFailure f where f.createdAt >= :since"
                + " group by f.userId", since);
        Set<Long> ids = new TreeSet<>(cancelled.keySet());
        ids.addAll(failed.keySet());
        List<Flag> flags = new ArrayList<>();
        for (Long id : ids) {
            long c = cancelled.getOrDefault(id, 0L), f = failed.getOrDefault(id, 0L);
            if (c < CANCEL_LIMIT && f < FAILURE_LIMIT) continue;
            User u = em.find(User.class, id);
            if (u != null) flags.add(new Flag(id, u.getEmail(), c, f, u.blocked()));
        }
        return flags;
    }

    private Map<Long, Long> counts(String jpql, Instant since) {
        Map<Long, Long> out = new HashMap<>();
        em.createQuery(jpql, Object[].class).setParameter("since", since).getResultList()
                .forEach(r -> out.put((Long) r[0], (Long) r[1]));
        return out;
    }
}
