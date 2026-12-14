package com.example.shop.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.shop.dto.Dtos.ProductPage;
import com.example.shop.dto.Dtos.ProductRequest;
import com.example.shop.dto.Dtos.ProductResponse;
import com.example.shop.dto.Dtos.ProductUpdateRequest;
import com.example.shop.entity.Product;
import com.example.shop.entity.Store;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.ProductRepository;
import com.example.shop.repository.StoreRepository;
import com.example.shop.security.AuthUser;
import com.example.shop.util.Money;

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

    private Product ownedProduct(@NonNull Long id, AuthUser user) {
        Product p = products.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
        Access.requireOwner(p.getStore(), user);
        return p;
    }

    @Transactional(readOnly = true)
    public ProductPage list(String slug, String q, int page, int limit) {
        Store s = store(slug);
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        boolean manager = auth != null && auth.getPrincipal() instanceof AuthUser u
                && ("ADMIN".equals(u.role()) || s.getOwner().getId().equals(u.id()));
        // Approval se pehle products sirf seller aur admin ko dikhte hain
        if (!s.approved() && !manager) return new ProductPage(java.util.List.of(), 1, limit, 0);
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
        Integer stock = req.stock();
        if (stock == null) {
            p.setStock(0);
        } else {
            p.setStock(stock);
        }
        p.setImageUrl(req.imageUrl());
        p.setCategory(req.category());
        if (req.brand() != null) p.setBrand(req.brand());
        if (req.images() != null) p.setImages(req.images());
        if (req.features() != null) p.setFeatures(req.features());
        if (req.specs() != null) p.setSpecs(req.specs());
        if (req.delivery() != null) p.setDelivery(req.delivery());
        if (req.returnPolicy() != null) p.setReturnPolicy(req.returnPolicy());
        if (req.mrp() != null) p.setMrpPaise(req.mrp().signum() > 0 ? Money.toPaise(req.mrp()) : null);
        return Mapper.product(products.save(p));
    }

    @Transactional
    public ProductResponse update(@NonNull Long id, AuthUser user, ProductUpdateRequest req) {
        Product p = ownedProduct(id, user);
        if (req.title() != null && !req.title().isBlank()) p.setTitle(req.title().trim());
        if (req.description() != null) p.setDescription(req.description());
        if (req.price() != null) p.setPricePaise(Money.toPaise(req.price()));
        if (req.stock() != null) p.setStock(req.stock());
        if (req.imageUrl() != null) p.setImageUrl(req.imageUrl());
        if (req.category() != null) p.setCategory(req.category());
        if (req.brand() != null) p.setBrand(req.brand());
        if (req.images() != null) p.setImages(req.images());
        if (req.features() != null) p.setFeatures(req.features());
        if (req.specs() != null) p.setSpecs(req.specs());
        if (req.delivery() != null) p.setDelivery(req.delivery());
        if (req.returnPolicy() != null) p.setReturnPolicy(req.returnPolicy());
        if (req.mrp() != null) p.setMrpPaise(req.mrp().signum() > 0 ? Money.toPaise(req.mrp()) : null);
        if (req.active() != null) p.setActive(req.active());
        return Mapper.product(p);
    }

    @Transactional
    public void delete(@NonNull Long id, AuthUser user) {
        ownedProduct(id, user).setActive(false);
    }
}