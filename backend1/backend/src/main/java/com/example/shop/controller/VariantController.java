package com.example.shop.controller;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.entity.Product;
import com.example.shop.entity.ProductVariant;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.ProductRepository;
import com.example.shop.repository.ProductVariantRepository;
import com.example.shop.security.AuthUser;
import com.example.shop.util.Money;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/products/{id}/variants")
public class VariantController {
    public record VariantRequest(@NotBlank @Size(max = 60) String label, @Size(max = 60) String baseLabel,
            @NotNull @DecimalMin("0") @DecimalMax("10000000") BigDecimal price, @Min(0) int stock) {}
    public record VariantView(Long productId, String label, BigDecimal price, int stock) {}

    private final ProductRepository products;
    private final ProductVariantRepository variants;

    public VariantController(ProductRepository products, ProductVariantRepository variants) {
        this.products = products;
        this.variants = variants;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<VariantView> list(@PathVariable Long id) {
        List<VariantView> out = new ArrayList<>();
        variants.findByProductId(id).ifPresent(current -> {
            for (ProductVariant v : variants.findByGroupIdOrderById(current.getGroupId())) {
                products.findById(v.getProductId()).filter(Product::isActive).ifPresent(p -> out.add(
                        new VariantView(p.getId(), v.getLabel(), Money.toRupees(p.getPricePaise()), p.getStock())));
            }
        });
        return out;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('MERCHANT','ADMIN')")
    @Transactional
    public List<VariantView> add(@PathVariable Long id, @AuthenticationPrincipal AuthUser user,
                                 @Valid @RequestBody VariantRequest req) {
        Product source = products.findById(id).filter(Product::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
        if (!source.getStore().getOwner().getId().equals(user.id()) && !"ADMIN".equals(user.role())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This is not your store.");
        }
        String label = req.label().trim();
        ProductVariant current = variants.findByProductId(id).orElse(null);
        String title = source.getTitle();
        if (current == null) {
            if (req.baseLabel() == null || req.baseLabel().isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Enter a label for the current product (for example: M)");
            }
            current = link(id, id, req.baseLabel().trim());
            source.setTitle(named(title, current.getLabel()));
        } else {
            title = title.replace(" (" + current.getLabel() + ")", "");
        }
        List<ProductVariant> group = variants.findByGroupIdOrderById(current.getGroupId());
        if (group.size() >= 30 || group.stream().anyMatch(v -> v.getLabel().equalsIgnoreCase(label))) {
            throw new ApiException(HttpStatus.CONFLICT, "This variant already exists or the limit of 30 is reached");
        }

        Product p = new Product();
        p.setStore(source.getStore());
        p.setTitle(named(title, label));
        p.setDescription(source.getDescription());
        p.setPricePaise(req.price().movePointRight(2).longValue());
        p.setStock(req.stock());
        p.setImageUrl(source.getImageUrl());
        p.setImages(source.getImages());
        p.setBrand(source.getBrand());
        p.setMrpPaise(source.getMrpPaise());
        p.setFeatures(source.getFeatures());
        p.setSpecs(source.getSpecs());
        p.setDelivery(source.getDelivery());
        p.setReturnPolicy(source.getReturnPolicy());
        p.setCategory(source.getCategory());
        link(products.save(p).getId(), current.getGroupId(), label);
        return list(id);
    }

    private ProductVariant link(Long productId, Long groupId, String label) {
        ProductVariant v = new ProductVariant();
        v.setProductId(productId);
        v.setGroupId(groupId);
        v.setLabel(label);
        return variants.save(v);
    }

    /** "Shirt" + "M" -> "Shirt (M)", 255 characters ke andar. */
    private static String named(String title, String label) {
        String suffix = " (" + label + ")";
        return title.substring(0, Math.min(title.length(), 255 - suffix.length())) + suffix;
    }
}
