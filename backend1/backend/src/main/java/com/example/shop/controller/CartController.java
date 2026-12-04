package com.example.shop.controller;

import com.example.shop.dto.Dtos.*;
import com.example.shop.security.AuthUser;
import com.example.shop.service.CartService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cart")
public class CartController {
    private final CartService cart;

    public CartController(CartService cart) {
        this.cart = cart;
    }

    @GetMapping
    public CartResponse get(@AuthenticationPrincipal AuthUser user) {
        return cart.get(user.id());
    }

    @PostMapping
    public CartResponse set(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody CartRequest req) {
        return cart.set(user.id(), req);
    }

    @DeleteMapping("/{productId}")
    public CartResponse remove(@AuthenticationPrincipal AuthUser user, @PathVariable Long productId) {
        return cart.remove(user.id(), productId);
    }
}
