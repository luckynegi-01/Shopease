package com.example.shop.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.shop.dto.Dtos.*;
import com.example.shop.dto.Dtos.StoreRequest;
import com.example.shop.dto.Dtos.StoreResponse;
import com.example.shop.entity.Store;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.StoreRepository;
import com.example.shop.repository.UserRepository;
import com.example.shop.security.AuthUser;
import com.example.shop.util.Slugs;

@Service
public class StoreService {
    private final StoreRepository stores;
    private final UserRepository users;

    public StoreService(StoreRepository stores, UserRepository users) {
        this.stores = stores;
        this.users = users;
    }

    @Transactional
    public StoreResponse create(AuthUser user, StoreRequest req) {
        String raw = (req.slug() != null && !req.slug().isBlank()) ? req.slug() : req.name();
        String slug = Slugs.of(raw);
        if (slug.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "Please provide a valid name/slug");
        if (stores.existsBySlug(slug)) throw new ApiException(HttpStatus.CONFLICT, "This store slug is already taken");

        Store s = new Store();
        s.setApproved(false); // admin approve karega tab products public honge
        s.setOwner(users.getReferenceById(user.id()));
        s.setName(req.name().trim());
        s.setSlug(slug);
        return Mapper.store(stores.save(s));
    }

    @Transactional(readOnly = true)
    public List<StoreResponse> mine(AuthUser user) {
        return stores.findByOwnerId(user.id()).stream().map(Mapper::store).toList();
    }

    @Transactional(readOnly = true)
    public StoreResponse get(String slug) {
        return stores.findBySlug(slug).map(Mapper::store)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Store not found"));
    }
}
