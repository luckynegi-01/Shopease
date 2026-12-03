package com.example.shop.service;

import com.example.shop.dto.Dtos.*;
import com.example.shop.entity.Product;
import com.example.shop.entity.Store;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.ProductRepository;
import com.example.shop.repository.StoreRepository;
import com.example.shop.security.AuthUser;
import com.example.shop.util.Money;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {
    private final ProductRepository products;
    private final StoreRepository stores;

    public ProductService(ProductRepository products, StoreRepository stores) {
        this.products = products;
        this.stores = stores;
    }

    private Store store(String slug) {
        return stores.findBySlug(slug).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Store not found"));
    }

    private Product ownedProduct(Long id, AuthUser user) {
        Product p = products.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
        Access.requireOwner(p.getStore(), user);
        return p;
    }

    @Transactional(readOnly = true)
    public ProductPage list(String slug, String q, int page, int limit) {
        Store s = store(slug);
        int pg = Math.max(1, page);
        int lim = Math.min(50, Math.max(1, limit));
        Page<Product> res = products.findByStoreIdAndActiveTrueAndTitleContainingIgnoreCase(
                s.getId(), q == null ? "" : q, PageRequest.of(pg - 1, lim, Sort.by(Sort.Direction.DESC, "id")));
        return new ProductPage(res.getContent().stream().map(Mapper::product).toList(), pg, lim, res.getTotalElements());
    }

    @Transactional(readOnly = true)
    public ProductResponse get(Long id) {
        return products.findByIdAndActiveTrue(id).map(Mapper::product)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
    }

    @Transactional
    public ProductResponse create(String slug, AuthUser user, ProductRequest req) {
        Store s = store(slug);
        Access.requireOwner(s, user);
        Product p = new Product();
        p.setStore(s);
        p.setTitle(req.title().trim());
        p.setDescription(req.description() == null ? "" : req.description());
        p.setPricePaise(Money.toPaise(req.price()));
        p.setStock(req.stock() == null ? 0 : req.stock());
        p.setImageUrl(req.imageUrl());
        return Mapper.product(products.save(p));
    }

    @Transactional
    public ProductResponse update(Long id, AuthUser user, ProductUpdateRequest req) {
        Product p = ownedProduct(id, user);
        if (req.title() != null && !req.title().isBlank()) p.setTitle(req.title().trim());
        if (req.description() != null) p.setDescription(req.description());
        if (req.price() != null) p.setPricePaise(Money.toPaise(req.price()));
        if (req.stock() != null) p.setStock(req.stock());
        if (req.imageUrl() != null) p.setImageUrl(req.imageUrl());
        if (req.active() != null) p.setActive(req.active());
        return Mapper.product(p);
    }

    /** Soft delete: purane orders ka record bana rehta hai. */
    @Transactional
    public void delete(Long id, AuthUser user) {
        ownedProduct(id, user).setActive(false);
    }
}
