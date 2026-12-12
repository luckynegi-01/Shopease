package com.example.shop.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.shop.dto.Dtos.CartItemResponse;
import com.example.shop.dto.Dtos.CartRequest;
import com.example.shop.dto.Dtos.CartResponse;
import com.example.shop.entity.CartItem;
import com.example.shop.entity.Product;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.CartItemRepository;
import com.example.shop.repository.ProductRepository;
import com.example.shop.repository.UserRepository;
import com.example.shop.util.Money;

@Service
public class CartService {
    private final CartItemRepository cart;
    private final ProductRepository products;
    private final UserRepository users;

    public CartService(CartItemRepository cart, ProductRepository products, UserRepository users) {
        this.cart = cart;
        this.products = products;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public CartResponse get(Long userId) {
        List<CartItemResponse> items = cart.findWithProductByUserId(userId).stream()
                .filter(c -> c.getProduct().isActive())
                .map(c -> {
                    Product p = c.getProduct();
                    BigDecimal line = Money.toRupees(p.getPricePaise() * c.getQuantity());
                    return new CartItemResponse(p.getId(), p.getTitle(), p.getStore().getSlug(), p.getPricePaise(),
                            Money.toRupees(p.getPricePaise()), c.getQuantity(), line, p.getStock(), p.getImageUrl());
                }).toList();
        BigDecimal total = items.stream().map(CartItemResponse::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CartResponse(items, total);
    }

    /** Quantity set karta hai. 0 bhejo to item hat jata hai. */
    @Transactional
    public CartResponse set(@NonNull Long userId, CartRequest req) {
        Integer requestedQuantity = req.quantity();
        int qty;
        if (requestedQuantity == null) {
            qty = 1;
        } else {
            qty = requestedQuantity;
        }
        Product p = products.findByIdAndActiveTrue(req.productId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
        if (qty == 0) {
            cart.deleteByUserIdAndProductId(userId, p.getId());
        } else {
            if (qty > p.getStock()) {
                throw new ApiException(HttpStatus.CONFLICT, "Only " + p.getStock() + " piece(s) left in stock");
            }
            CartItem item = cart.findByUserIdAndProductId(userId, p.getId()).orElseGet(() -> {
                CartItem c = new CartItem();
                c.setUser(users.getReferenceById(userId));
                c.setProduct(p);
                return c;
            });
            item.setQuantity(qty);
            cart.save(item);
        }
        cart.flush();
        return get(userId);
    }

    @Transactional
    public CartResponse remove(Long userId, Long productId) {
        cart.deleteByUserIdAndProductId(userId, productId);
        cart.flush();
        return get(userId);
    }
}
