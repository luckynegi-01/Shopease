package com.example.shop.controller;

import com.example.shop.entity.WishlistItem;
import com.example.shop.repository.ProductRepository;
import com.example.shop.repository.WishlistRepository;
import com.example.shop.security.AuthUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/wishlist")
public class WishlistController {
    public record Ids(@NotNull @Size(max = 200) List<@NotNull Long> ids) {}

    private final WishlistRepository wishlist;
    private final ProductRepository products;

    public WishlistController(WishlistRepository wishlist, ProductRepository products) {
        this.wishlist = wishlist;
        this.products = products;
    }

    @GetMapping
    public List<Long> list(@AuthenticationPrincipal AuthUser user) {
        return wishlist.findByUserId(user.id()).stream().map(WishlistItem::getProductId).toList();
    }

    @PutMapping("/{productId}")
    @Transactional
    public List<Long> add(@AuthenticationPrincipal AuthUser user, @PathVariable Long productId) {
        save(user.id(), productId);
        return list(user);
    }

    @DeleteMapping("/{productId}")
    @Transactional
    public List<Long> remove(@AuthenticationPrincipal AuthUser user, @PathVariable Long productId) {
        wishlist.findByUserIdAndProductId(user.id(), productId).ifPresent(wishlist::delete);
        return list(user);
    }

    /** Browser mein pehle se saved wishlist ko account mein jodna. */
    @PostMapping("/merge")
    @Transactional
    public List<Long> merge(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody Ids req) {
        req.ids().stream().distinct().forEach(id -> save(user.id(), id));
        return list(user);
    }

    private void save(Long userId, Long productId) {
        if (wishlist.findByUserIdAndProductId(userId, productId).isPresent()) return;
        // Hata diya gaya product chupchaap chhod do
        products.findByIdAndActiveTrue(productId).ifPresent(p -> {
            WishlistItem item = new WishlistItem();
            item.setUserId(userId);
            item.setProductId(productId);
            item.setPriceAtAddPaise(p.getPricePaise());
            wishlist.save(item);
        });
    }
}
