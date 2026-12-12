package com.example.shop.service;

import com.example.shop.dto.Dtos.*;
import com.example.shop.entity.Role;
import com.example.shop.entity.User;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.CartItemRepository;
import com.example.shop.repository.UserRepository;
import com.example.shop.security.AuthUser;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Users CRUD: admin sab users par, normal user sirf apne account par kaam kar sakta hai. */
@Service
public class UserService {
    private final UserRepository users;
    private final CartItemRepository cart;
    private final PasswordEncoder encoder;

    public UserService(UserRepository users, CartItemRepository cart, PasswordEncoder encoder) {
        this.users = users;
        this.cart = cart;
        this.encoder = encoder;
    }

    private static boolean isAdmin(AuthUser me) {
        return "ADMIN".equals(me.role());
    }

    private User target(@NonNull Long id, AuthUser me) {
        if (!isAdmin(me) && !Long.valueOf(me.id()).equals(id)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only view/modify your own account");
        }
        return users.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
    }

    @Transactional(readOnly = true)
    public List<UserDto> list() {
        return users.findAll().stream().map(Mapper::user).toList();
    }

    @Transactional(readOnly = true)
    public UserDto get(@NonNull Long id, AuthUser me) {
        return Mapper.user(target(id, me));
    }

    @Transactional
    public UserDto update(@NonNull Long id, AuthUser me, UpdateUserRequest req) {
        User u = target(id, me);
                if (!isAdmin(me) && (req.password() != null
                || (req.email() != null && !req.email().trim().equalsIgnoreCase(u.getEmail())))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Password or email cannot be changed from here");
        }
        if (req.name() != null && !req.name().isBlank()) u.setName(req.name().trim());
        if (req.email() != null && !req.email().isBlank()) {
            String email = req.email().trim().toLowerCase();
            if (!email.equals(u.getEmail()) && users.existsByEmail(email)) {
                throw new ApiException(HttpStatus.CONFLICT, "This email is already registered");
            }
            u.setEmail(email);
        }
        if (req.password() != null) u.setPasswordHash(encoder.encode(req.password()));
        if (req.role() != null && !req.role().isBlank()) {
            if (!isAdmin(me)) throw new ApiException(HttpStatus.FORBIDDEN, "Only an admin can change the role");
            try {
                u.setRole(Role.valueOf(req.role().trim().toUpperCase()));
            } catch (IllegalArgumentException e) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Role can be CUSTOMER, MERCHANT, or ADMIN");
            }
        }
        return Mapper.user(u);
    }

    @Transactional
    public void delete(@NonNull Long id, AuthUser me) {
        User u = target(id, me);
        if (u.getRole() == Role.ADMIN) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "An admin account cannot be deleted");
        }
        try {
            cart.deleteByUserId(id);
            users.delete(u);
            users.flush();
        } catch (DataIntegrityViolationException e) {
            throw new ApiException(HttpStatus.CONFLICT, "This user cannot be deleted because they have existing orders or stores");
        }
    }
}
