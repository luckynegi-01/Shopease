package com.example.shop.controller;

import java.util.List;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.entity.Banner;
import com.example.shop.entity.Category;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.BannerRepository;
import com.example.shop.repository.CategoryRepository;

import jakarta.persistence.EntityManager;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Categories aur banners: padhna public, badalna sirf admin. */
@RestController
@RequestMapping("/api")
public class ContentController {
    public record CategoryRequest(@NotBlank @Size(max = 100) String name, @Size(max = 16) String icon) {}
    public record BannerRequest(@NotBlank @Size(max = 120) String title,
            @NotBlank @Size(max = 600) @Pattern(regexp = "https://.+", message = "Image URL must start with https://") String imageUrl,
            @Size(max = 600) @Pattern(regexp = "|https://.+|/(?!/).*", message = "Link must be /path or https://") String linkUrl) {}

    private final CategoryRepository categories;
    private final BannerRepository banners;
    private final EntityManager em;

    public ContentController(CategoryRepository categories, BannerRepository banners, EntityManager em) {
        this.categories = categories;
        this.banners = banners;
        this.em = em;
    }

    /** Pehli baar table khali ho to purani hardcoded categories daal do. */
    @EventListener(ApplicationReadyEvent.class)
    public void seed() {
        if (categories.count() > 0) return;
        List.of("Electronics", "Fashion", "Home & Living", "Beauty & Personal Care", "Sports & Outdoors",
                "Toys & Games", "Automotive", "Books & Stationery", "Health & Wellness")
                .forEach(n -> save(n, null));
    }

    @GetMapping("/categories")
    public List<Category> categories() {
        return categories.findAll(Sort.by("id"));
    }

    @PostMapping("/categories")
    @PreAuthorize("hasRole('ADMIN')")
    public Category addCategory(@Valid @RequestBody CategoryRequest req) {
        return save(req.name().trim(), req.icon());
    }

    @DeleteMapping("/categories/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public void deleteCategory(@PathVariable Long id) {
        Category c = categories.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Category not found"));
        long used = em.createQuery("select count(p) from Product p where p.category = :name", Long.class)
                .setParameter("name", c.getName()).getSingleResult();
        if (used > 0) throw new ApiException(HttpStatus.CONFLICT, used + " products use this category");
        categories.delete(c);
    }

    @GetMapping("/banners")
    public List<Banner> banners() {
        return banners.findAll(Sort.by("id"));
    }

    @PostMapping("/banners")
    @PreAuthorize("hasRole('ADMIN')")
    public Banner addBanner(@Valid @RequestBody BannerRequest req) {
        Banner b = new Banner();
        b.setTitle(req.title().trim());
        b.setImageUrl(req.imageUrl().trim());
        b.setLinkUrl(req.linkUrl() == null ? "" : req.linkUrl().trim());
        return banners.save(b);
    }

    @PatchMapping("/banners/{id}/toggle")
    @PreAuthorize("hasRole('ADMIN')")
    public Banner toggleBanner(@PathVariable Long id) {
        Banner b = banners.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Banner not found"));
        b.setActive(!b.isActive());
        return banners.save(b);
    }

    @DeleteMapping("/banners/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public void deleteBanner(@PathVariable Long id) {
        banners.deleteById(id);
    }

    private Category save(String name, String icon) {
        Category c = new Category();
        c.setName(name);
        c.setIcon(icon);
        return categories.save(c); // duplicate naam par unique constraint -> 409
    }
}
