package com.example.shop.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.repository.ProductRepository;
import com.example.shop.repository.StoreRepository;

/** /sitemap.xml: home, har active product aur har store. (Frontend vercel.json is URL ko yahan forward karta hai.) */
@RestController
public class SitemapController {
    private static final int LIMIT = 5000;

    private final ProductRepository products;
    private final StoreRepository stores;
    private final String site;

    public SitemapController(ProductRepository products, StoreRepository stores,
                             @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.products = products;
        this.stores = stores;
        this.site = frontendUrl.trim().replaceAll("/+$", "");
    }

    @GetMapping(value = "/sitemap.xml", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> sitemap() {
        StringBuilder x = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
        add(x, "/");
        products.findAll(PageRequest.of(0, LIMIT, Sort.by("id"))).stream()
                .filter(p -> p.isActive()).forEach(p -> add(x, "/product/" + p.getId()));
        stores.findAll(PageRequest.of(0, LIMIT, Sort.by("id"))).stream()
                .filter(s -> s.getSlug() != null && !s.getSlug().isBlank()).forEach(s -> add(x, "/store/" + s.getSlug()));
        return ResponseEntity.ok().header("Cache-Control", "public, max-age=3600").body(x.append("</urlset>").toString());
    }

    private void add(StringBuilder x, String path) {
        String url = (site + path).replace("&", "&amp;").replace("<", "&lt;");
        x.append("  <url><loc>").append(url).append("</loc></url>\n");
    }
}
