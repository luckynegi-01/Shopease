package com.example.shop.controller;

import com.example.shop.dto.Dtos.AdminOrderResponse;
import com.example.shop.dto.Dtos.AdminProductResponse;
import com.example.shop.dto.Dtos.AdminStoreResponse;
import com.example.shop.entity.Store;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.OrderRepository;
import com.example.shop.repository.ProductRepository;
import com.example.shop.repository.StoreRepository;
import com.example.shop.util.Money;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Sirf main admin ke liye. Users ke liye existing /api/users use hota hai,
 * order status ke liye existing PATCH /api/orders/{id}/status,
 * product hide/show ke liye existing PATCH /api/products/{id} (admin sab par kaam kar sakta hai).
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    private static final Sort NEWEST = Sort.by(Sort.Direction.DESC, "id");
    private final StoreRepository stores;
    private final ProductRepository products;
    private final OrderRepository orders;

    public AdminController(StoreRepository stores, ProductRepository products, OrderRepository orders) {
        this.stores = stores;
        this.products = products;
        this.orders = orders;
    }

    @GetMapping("/stores")
    @Transactional(readOnly = true)
    public List<AdminStoreResponse> stores() {
        return stores.findAll(NEWEST).stream()
                .map(s -> new AdminStoreResponse(s.getId(), s.getName(), s.getSlug(),
                        s.getOwner().getName(), s.getOwner().getEmail()))
                .toList();
    }

    @DeleteMapping("/stores/{id}")
    @Transactional
    public Map<String, Object> deleteStore(@PathVariable Long id) {
        Store s = stores.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Store not found"));
        try {
            stores.delete(s);
            stores.flush();
        } catch (DataIntegrityViolationException e) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "This store still has products or orders. Hide its products instead.");
        }
        return Map.of("ok", true);
    }

    /** Active aur hidden dono products. */
    @GetMapping("/products")
    @Transactional(readOnly = true)
    public List<AdminProductResponse> products() {
        return products.findAll(NEWEST).stream()
                .map(p -> new AdminProductResponse(p.getId(), p.getTitle(), Money.toRupees(p.getPricePaise()),
                        p.getStock(), p.isActive(), p.getStore().getName(), p.getStore().getSlug()))
                .toList();
    }

    @GetMapping("/orders")
    @Transactional(readOnly = true)
    public List<AdminOrderResponse> orders() {
        return orders.findAll(NEWEST).stream()
                .map(o -> new AdminOrderResponse(o.getId(), o.getStore().getName(), o.getUser().getName(),
                        o.getUser().getEmail(), Money.toRupees(o.getTotalPaise()), o.getStatus().name(),
                        o.getPaymentStatus().name(), o.getCreatedAt()))
                .toList();
    }
}
