package com.example.shop.controller;

import com.example.shop.dto.Dtos.*;
import com.example.shop.security.AuthUser;
import com.example.shop.service.StoreService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/stores")
public class StoreController {
    private final StoreService stores;

    public StoreController(StoreService stores) {
        this.stores = stores;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('MERCHANT','ADMIN')")
    public StoreResponse create(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody StoreRequest req) {
        return stores.create(user, req);
    }

    @GetMapping("/mine")
    @PreAuthorize("hasAnyRole('MERCHANT','ADMIN')")
    public List<StoreResponse> mine(@AuthenticationPrincipal AuthUser user) {
        return stores.mine(user);
    }

    @GetMapping("/{slug}")
    public StoreResponse get(@PathVariable String slug) {
        return stores.get(slug);
    }
}
