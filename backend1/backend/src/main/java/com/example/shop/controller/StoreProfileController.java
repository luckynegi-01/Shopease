package com.example.shop.controller;

import com.example.shop.entity.Store;
import com.example.shop.entity.StoreProfile;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.StoreProfileRepository;
import com.example.shop.repository.StoreRepository;
import com.example.shop.security.AuthUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/stores/{slug}/profile")
public class StoreProfileController {
    private static final String LINK = "|https://\\S+";

    public record Profile(@NotNull @Size(max = 600) @Pattern(regexp = LINK) String logoUrl,
                          @NotNull @Size(max = 600) @Pattern(regexp = LINK) String bannerUrl,
                          @NotNull @Size(max = 2000) String about) {}

    private final StoreRepository stores;
    private final StoreProfileRepository profiles;

    public StoreProfileController(StoreRepository stores, StoreProfileRepository profiles) {
        this.stores = stores;
        this.profiles = profiles;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public Profile get(@PathVariable String slug) {
        return profiles.findByStoreId(store(slug).getId())
                .map(p -> new Profile(p.getLogoUrl(), p.getBannerUrl(), p.getAbout()))
                .orElseGet(() -> new Profile("", "", ""));
    }

    /** Sirf store ka owner ya admin. */
    @PutMapping
    @Transactional
    public Profile save(@PathVariable String slug, @AuthenticationPrincipal AuthUser user,
                        @Valid @RequestBody Profile req) {
        Store s = store(slug);
        if (!"ADMIN".equals(user.role()) && !s.getOwner().getId().equals(user.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This is not your store.");
        }
        StoreProfile p = profiles.findByStoreId(s.getId()).orElseGet(StoreProfile::new);
        p.setStoreId(s.getId());
        p.setLogoUrl(req.logoUrl());
        p.setBannerUrl(req.bannerUrl());
        p.setAbout(req.about().trim());
        profiles.save(p);
        return req;
    }

    private Store store(String slug) {
        return stores.findBySlug(slug)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Store not found"));
    }
}
