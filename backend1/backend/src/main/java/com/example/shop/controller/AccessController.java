package com.example.shop.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.entity.Role;
import com.example.shop.entity.Store;
import com.example.shop.entity.User;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.StoreRepository;
import com.example.shop.repository.UserRepository;

/** Seller approval aur user block/unblock. */
@RestController
@RequestMapping("/api/admin/access")
@PreAuthorize("hasRole('ADMIN')")
public class AccessController {
    public record StoreRow(Long id, String name, String owner, boolean approved) {}
    public record UserRow(Long id, String email, String role, boolean blocked) {}
    public record Overview(List<StoreRow> stores, List<UserRow> users) {}

    private final StoreRepository stores;
    private final UserRepository users;

    public AccessController(StoreRepository stores, UserRepository users) {
        this.stores = stores;
        this.users = users;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public Overview overview() {
        return new Overview(
                stores.findAll().stream().map(s -> new StoreRow(s.getId(), s.getName(), s.getOwner().getEmail(), s.approved())).toList(),
                users.findAll().stream().map(u -> new UserRow(u.getId(), u.getEmail(), u.getRole().name(), u.blocked())).toList());
    }

    @PatchMapping("/stores/{id}")
    @Transactional
    public void approve(@PathVariable Long id, @RequestParam boolean approved) {
        Store s = stores.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Store not found"));
        s.setApproved(approved);
    }

    @PatchMapping("/users/{id}")
    @Transactional
    public void block(@PathVariable Long id, @RequestParam boolean blocked) {
        User u = users.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        if (u.getRole() == Role.ADMIN) throw new ApiException(HttpStatus.CONFLICT, "An admin cannot be blocked");
        u.setBlocked(blocked);
    }
}
