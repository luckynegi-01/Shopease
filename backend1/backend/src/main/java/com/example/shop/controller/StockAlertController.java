package com.example.shop.controller;

import com.example.shop.entity.StockAlert;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.ProductRepository;
import com.example.shop.repository.StockAlertRepository;
import com.example.shop.security.AuthUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
public class StockAlertController {
    private final StockAlertRepository alerts;
    private final ProductRepository products;

    public StockAlertController(StockAlertRepository alerts, ProductRepository products) {
        this.alerts = alerts;
        this.products = products;
    }

    @PostMapping("/api/products/{id}/notify-me")
    public void notifyMe(@PathVariable Long id, @AuthenticationPrincipal AuthUser user) {
        if (products.findByIdAndActiveTrue(id).isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Product not found");
        }
        if (alerts.existsByUserIdAndProductId(user.id(), id)) return;
        StockAlert a = new StockAlert();
        a.setUserId(user.id());
        a.setProductId(id);
        alerts.save(a);
    }
}
