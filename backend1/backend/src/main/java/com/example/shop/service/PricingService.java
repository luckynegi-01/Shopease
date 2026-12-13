package com.example.shop.service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.example.shop.entity.Coupon;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.CouponRepository;

import jakarta.persistence.EntityManager;

/** Shipping aur coupon ka hisaab ek hi jagah, taaki cart aur checkout mein same total aaye. */
@Service
public class PricingService {
    /** orderIndex: kis store ke order par discount lagega. */
    public record Discount(String code, int orderIndex, long paise) {}

    private final CouponRepository coupons;
    private final EntityManager em;
    private final long fee, freeAbove;

    public PricingService(CouponRepository coupons, EntityManager em,
                          @Value("${app.shipping.fee-paise:4900}") long fee,
                          @Value("${app.shipping.free-above-paise:49900}") long freeAbove) {
        this.coupons = coupons;
        this.em = em;
        this.fee = fee;
        this.freeAbove = freeAbove;
    }

    /** Har store ka order alag ship hota hai, isliye shipping har order par alag. */
    public long shipping(long subtotal) {
        return subtotal >= freeAbove ? 0 : fee;
    }

    /** Coupon sabse bade order par ek baar lagta hai. */
    public Discount discount(String code, Long userId, List<Long> subtotals) {
        if (code == null || code.isBlank()) return new Discount(null, -1, 0);
        Coupon c = coupons.findByCode(code.trim().toUpperCase(Locale.ROOT))
                .filter(x -> x.isActive() && (x.getExpiresOn() == null
                        || !x.getExpiresOn().isBefore(LocalDate.now(ZoneId.of("Asia/Kolkata")))))
                .orElseThrow(() -> error("This coupon is invalid or expired"));
        long used = em.createQuery("select count(o) from Order o where o.user.id = :user and o.couponCode = :code"
                        + " and o.status <> com.example.shop.entity.OrderStatus.CANCELLED", Long.class)
                .setParameter("user", userId).setParameter("code", c.getCode()).getSingleResult();
        if (used > 0) throw error("You have already used this coupon");

        int best = 0;
        for (int i = 1; i < subtotals.size(); i++) if (subtotals.get(i) > subtotals.get(best)) best = i;
        long subtotal = subtotals.get(best);
        if (subtotal < c.getMinPaise()) {
            throw error("Add more items from one store. Minimum order is Rs " + c.getMinPaise() / 100);
        }
        long off = c.getPercent() > 0 ? subtotal * c.getPercent() / 100 : c.getFlatPaise();
        if (c.getPercent() > 0 && c.getMaxDiscountPaise() > 0) off = Math.min(off, c.getMaxDiscountPaise());
        // Razorpay ko kam se kam 1 rupya chahiye
        return new Discount(c.getCode(), best, Math.max(0, Math.min(off, subtotal - 100)));
    }

    private static ApiException error(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }
}
