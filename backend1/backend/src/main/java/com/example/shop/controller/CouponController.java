package com.example.shop.controller;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.entity.CartItem;
import com.example.shop.entity.Coupon;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.CartItemRepository;
import com.example.shop.repository.CouponRepository;
import com.example.shop.security.AuthUser;
import com.example.shop.service.PricingService;
import com.example.shop.util.Money;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

@RestController
@RequestMapping("/api")
public class CouponController {
    public record Quote(BigDecimal subtotal, BigDecimal shipping, BigDecimal discount, BigDecimal total, String coupon) {}
    public record CouponRequest(@NotNull @Pattern(regexp = "[A-Za-z0-9]{3,30}", message = "Code: 3-30 letters or numbers") String code,
            @Min(0) @Max(90) int percent, @Min(0) @Max(100000) long flat, @Min(0) @Max(1000000) long minOrder,
            @Min(0) @Max(100000) long maxDiscount, LocalDate expiresOn) {}

    private final CouponRepository coupons;
    private final CartItemRepository cart;
    private final PricingService pricing;

    public CouponController(CouponRepository coupons, CartItemRepository cart, PricingService pricing) {
        this.coupons = coupons;
        this.cart = cart;
        this.pricing = pricing;
    }

    @GetMapping("/checkout/quote")
    @Transactional(readOnly = true)
    public Quote quote(@AuthenticationPrincipal AuthUser user, @RequestParam(defaultValue = "") String coupon) {
        Map<Long, Long> byStore = new LinkedHashMap<>();
        for (CartItem ci : cart.findWithProductByUserId(user.id())) {
            byStore.merge(ci.getProduct().getStore().getId(), ci.getProduct().getPricePaise() * ci.getQuantity(), Long::sum);
        }
        if (byStore.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "Your cart is empty.");
        List<Long> subtotals = new ArrayList<>(byStore.values());
        PricingService.Discount d = pricing.discount(coupon, user.id(), subtotals);
        long subtotal = subtotals.stream().mapToLong(Long::longValue).sum();
        long shipping = subtotals.stream().mapToLong(pricing::shipping).sum();
        return new Quote(Money.toRupees(subtotal), Money.toRupees(shipping), Money.toRupees(d.paise()),
                Money.toRupees(subtotal + shipping - d.paise()), d.code());
    }

    @GetMapping("/coupons")
    
    @PreAuthorize("hasAnyRole('ADMIN','MERCHANT')")
    public List<Coupon> list() {
        return coupons.findAll();
    }

    @PostMapping("/coupons")
    @PreAuthorize("hasRole('ADMIN')")
    public Coupon add(@Valid @RequestBody CouponRequest req) {
        if ((req.percent() > 0) == (req.flat() > 0)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Enter either a percent or a flat discount, not both");
        }
        String code = req.code().toUpperCase(Locale.ROOT);
        if (coupons.findByCode(code).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "A coupon with this code already exists");
        }
        Coupon c = new Coupon();
        c.setCode(code);
        c.setPercent(req.percent());
        c.setFlatPaise(req.flat() * 100);
        c.setMinPaise(req.minOrder() * 100);
        c.setMaxDiscountPaise(req.maxDiscount() * 100);
        c.setExpiresOn(req.expiresOn());
        return coupons.save(c);
    }

    @PatchMapping("/coupons/{id}/toggle")
    @PreAuthorize("hasRole('ADMIN')")
    public Coupon toggle(@PathVariable Long id) {
        Coupon c = coupons.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Coupon not found"));
        c.setActive(!c.isActive());
        return coupons.save(c);
    }
}
