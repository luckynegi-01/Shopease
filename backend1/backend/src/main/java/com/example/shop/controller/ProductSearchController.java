package com.example.shop.controller;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.dto.Dtos.CatalogProduct;
import com.example.shop.entity.Product;
import com.example.shop.util.Money;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

/** Server-side search, filter, sort aur pagination. Public endpoint. */
@RestController
public class ProductSearchController {
    public record SearchPage(List<CatalogProduct> products, int page, int limit, long total, long totalPages) {}

    private final EntityManager em;

    public ProductSearchController(EntityManager em) {
        this.em = em;
    }

    @GetMapping("/api/products/search")
    @Transactional(readOnly = true)
    public SearchPage search(@RequestParam(defaultValue = "") String q,
                             @RequestParam(defaultValue = "") String category,
                             @RequestParam(required = false) BigDecimal minPrice,
                             @RequestParam(required = false) BigDecimal maxPrice,
                             @RequestParam(defaultValue = "false") boolean inStock,
                             @RequestParam(defaultValue = "newest") String sort,
                             @RequestParam(defaultValue = "1") int page,
                             @RequestParam(defaultValue = "12") int limit) {
        int size = Math.min(Math.max(limit, 1), 48);
        int number = Math.min(Math.max(page, 1), 10_000);

        // Query ke tukde fixed hain; user ki value hamesha parameter se jati hai (SQL injection safe)
        StringBuilder where = new StringBuilder(" from Product p join p.store s where p.active = true");
        Map<String, Object> params = new HashMap<>();
        if (!q.isBlank()) {
            where.append(" and (lower(p.title) like :q escape '!' or lower(p.description) like :q escape '!'")
                    .append(" or lower(p.brand) like :q escape '!' or lower(s.name) like :q escape '!')");
            String term = q.trim().toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_");
            params.put("q", "%" + term + "%");
        }
        if (!category.isBlank()) {
            where.append(" and p.category = :category");
            params.put("category", category);
        }
        if (minPrice != null) {
            where.append(" and p.pricePaise >= :min");
            params.put("min", paise(minPrice));
        }
        if (maxPrice != null) {
            where.append(" and p.pricePaise <= :max");
            params.put("max", paise(maxPrice));
        }
        if (inStock) where.append(" and p.stock > 0");

        String order = switch (sort) {
            case "price_asc" -> "p.pricePaise asc, p.id desc";
            case "price_desc" -> "p.pricePaise desc, p.id desc";
            default -> "p.id desc";
        };

        TypedQuery<Long> count = em.createQuery("select count(p)" + where, Long.class);
        TypedQuery<Product> select = em.createQuery("select p" + where + " order by " + order, Product.class);
        params.forEach((k, v) -> {
            count.setParameter(k, v);
            select.setParameter(k, v);
        });
        long total = count.getSingleResult();
        List<CatalogProduct> products = select.setFirstResult((number - 1) * size).setMaxResults(size)
                .getResultList().stream()
                .map(p -> new CatalogProduct(p.getId(), p.getTitle(), p.getDescription(),
                        Money.toRupees(p.getPricePaise()), p.getStock(), p.getImageUrl(),
                        p.getStore().getName(), p.getStore().getSlug(), p.getCategory()))
                .toList();
        return new SearchPage(products, number, size, total, (total + size - 1) / size);
    }

    private static long paise(BigDecimal rupees) {
        return rupees.max(BigDecimal.ZERO).min(BigDecimal.valueOf(1_000_000_000)).movePointRight(2).longValue();
    }
}
