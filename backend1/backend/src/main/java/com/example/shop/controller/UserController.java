package com.example.shop.controller;

import com.example.shop.dto.Dtos.*;
import com.example.shop.security.AuthUser;
import com.example.shop.service.UserService;
import jakarta.validation.Valid;
import org.springframework.lang.NonNull;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService users;

    public UserController(UserService users) {
        this.users = users;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<UserDto> list() {
        return users.list();
    }

    @GetMapping("/{id}")
    public UserDto get(@PathVariable @NonNull Long id, @AuthenticationPrincipal AuthUser me) {
        return users.get(id, me);
    }

    @PutMapping("/{id}")
    public UserDto update(@PathVariable @NonNull Long id, @AuthenticationPrincipal AuthUser me,
                          @Valid @RequestBody UpdateUserRequest req) {
        return users.update(id, me, req);
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable @NonNull Long id, @AuthenticationPrincipal AuthUser me) {
        users.delete(id, me);
        return Map.of("ok", true);
    }
}
