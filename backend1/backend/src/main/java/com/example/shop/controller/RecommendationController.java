package com.example.shop.controller;

import com.example.shop.dto.Dtos.CatalogProduct;
import com.example.shop.entity.Product;
import com.example.shop.entity.RecentView;
import com.example.shop.repository.ProductRepository;
import com.example.shop.repository.RecentViewRepository;
import com.example.shop.security.AuthUser;
import com.example.shop.util.Money;
import jakarta.persistence.EntityManager;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api")
public class RecommendationController {
    private static final int SHOW = 8, KEEP = 20;

    private final ProductRepository products;
    private final RecentViewRepository views;
    private final EntityManager em;

    public RecommendationController(ProductRepository products, RecentViewRepository views, EntityManager em) {
        this.products = products;
        this.views = views;
        this.em = em;
    }

    /** Same category ya same store; same category wale pehle. */
    @GetMapping("/products/{id}/similar")
    @Transactional(readOnly = true)
    public List<CatalogProduct> similar(@PathVariable Long id) {
        Product p = products.findByIdAndActiveTrue(id).orElse(null);
        if (p == null) return List.of();
        String category = p.getCategory() == null ? "" : p.getCategory();
        return em.createQuery("select x from Product x join x.store s where x.id <> :id and x.active = true"
                        + " and x.stock > 0 and (s.approved is null or s.approved = true)"
                        + " and ((:category <> '' and x.category = :category) or s.id = :store)"
                        + " order by case when x.category = :category then 0 else 1 end, x.id desc", Product.class)
                .setParameter("id", id).setParameter("category", category)
                .setParameter("store", p.getStore().getId())
                .setMaxResults(SHOW).getResultList().stream().map(RecommendationController::view).toList();
    }

    @PostMapping("/recently-viewed/{id}")
    @Transactional
    public void viewed(@PathVariable Long id, @AuthenticationPrincipal AuthUser user) {
        if (products.findByIdAndActiveTrue(id).isEmpty()) return;
        RecentView v = views.findByUserIdAndProductId(user.id(), id).orElseGet(RecentView::new);
        v.setUserId(user.id());
        v.setProductId(id);
        v.setViewedAt(Instant.now());
        views.saveAndFlush(v);
        List<RecentView> all = views.findByUserIdOrderByViewedAtDesc(user.id());
        if (all.size() > KEEP) views.deleteAll(all.subList(KEEP, all.size()));
    }

    @GetMapping("/recently-viewed")
    @Transactional(readOnly = true)
    public List<CatalogProduct> recent(@AuthenticationPrincipal AuthUser user) {
        return views.findByUserIdOrderByViewedAtDesc(user.id()).stream()
                .map(v -> products.findByIdAndActiveTrue(v.getProductId()))
                .flatMap(Optional::stream).limit(SHOW + 1).map(RecommendationController::view).toList();
    }

    private static CatalogProduct view(Product p) {
        return new CatalogProduct(p.getId(), p.getTitle(), p.getDescription(), Money.toRupees(p.getPricePaise()),
                p.getStock(), p.getImageUrl(), p.getStore().getName(), p.getStore().getSlug(), p.getCategory());
    }
}
