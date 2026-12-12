package com.example.shop.controller;

import com.example.shop.dto.Dtos.*;
import com.example.shop.security.AuthUser;
import com.example.shop.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class ProductController {
    private final ProductService products;

    public ProductController(ProductService products) {
        this.products = products;
    }

    @GetMapping("/stores/{slug}/products")
    public ProductPage list(@PathVariable String slug,
                            @RequestParam(defaultValue = "") String q,
                            @RequestParam(defaultValue = "1") int page,
                            @RequestParam(defaultValue = "20") int limit) {
        return products.list(slug, q, page, limit);
    }

    @GetMapping("/products/{id}")
    public ProductResponse get(@PathVariable Long id) {
        return products.get(id);
    }

    @PostMapping("/stores/{slug}/products")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('MERCHANT','ADMIN')")
    public ProductResponse create(@PathVariable String slug, @AuthenticationPrincipal AuthUser user,
                                  @Valid @RequestBody ProductRequest req) {
        return products.create(slug, user, req);
    }

    @PatchMapping("/products/{id}")
    @PreAuthorize("hasAnyRole('MERCHANT','ADMIN')")
    public ProductResponse update(@PathVariable @NonNull Long id, @AuthenticationPrincipal AuthUser user,
                                  @Valid @RequestBody ProductUpdateRequest req) {
        return products.update(id, user, req);
    }

    @DeleteMapping("/products/{id}")
    @PreAuthorize("hasAnyRole('MERCHANT','ADMIN')")
    public Map<String, Object> delete(@PathVariable @NonNull Long id, @AuthenticationPrincipal AuthUser user) {
        products.delete(id, user);
        return Map.of("ok", true);
    }
}
