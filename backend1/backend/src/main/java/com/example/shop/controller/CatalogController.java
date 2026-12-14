package com.example.shop.controller;

import com.example.shop.dto.Dtos.*;
import com.example.shop.repository.*;
import com.example.shop.util.Money;
import org.springframework.data.domain.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api")
public class CatalogController {
    private final ProductRepository products;
    private final StoreRepository stores;

    public CatalogController(ProductRepository products, StoreRepository stores) {
        this.products = products;
        this.stores = stores;
    }

    @GetMapping("/products")
    @Transactional(readOnly = true)
    public List<CatalogProduct> allProducts(@RequestParam(defaultValue = "") String q,
                                            @RequestParam(defaultValue = "300") int limit) {
        int lim = Math.min(500, Math.max(1, limit));
        return products.findByActiveTrueAndTitleContainingIgnoreCase(q,
                        PageRequest.of(0, lim, Sort.by(Sort.Direction.DESC, "id")))
                .getContent().stream()
                .map(p -> new CatalogProduct(p.getId(), p.getTitle(), p.getDescription(),
                        Money.toRupees(p.getPricePaise()), p.getStock(), p.getImageUrl(),
                        p.getStore().getName(), p.getStore().getSlug(), p.getCategory()))
                .toList();
    }

    @GetMapping("/stores")
    @Transactional(readOnly = true)
    public List<StoreResponse> allStores() {
        return stores.findAll(Sort.by(Sort.Direction.DESC, "id")).stream()
                .filter(com.example.shop.entity.Store::approved)
                .map(s -> new StoreResponse(s.getId(), s.getName(), s.getSlug()))
                .toList();
    }
}