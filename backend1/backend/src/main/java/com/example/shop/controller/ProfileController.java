package com.example.shop.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.entity.Address;
import com.example.shop.entity.Role;
import com.example.shop.entity.User;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.AddressRepository;
import com.example.shop.repository.CartItemRepository;
import com.example.shop.security.AuthUser;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.persistence.EntityManager;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Profile, saved addresses, preferences aur account delete. Har user sirf apna data dekh aur badal sakta hai. */
@RestController
@RequestMapping("/api/account")
public class ProfileController {
    public record Profile(String name, String email, String phone, String gender, String dob, String bio, String avatarUrl) {}

    public record ProfileUpdate(@NotBlank @Size(max = 80) String name,
            @Pattern(regexp = "|[6-9]\\d{9}", message = "Enter a valid 10 digit mobile number") String phone,
            @Pattern(regexp = "|Male|Female|Other", message = "Invalid gender") String gender,
            @Pattern(regexp = "|\\d{4}-\\d{2}-\\d{2}", message = "Invalid date of birth") String dob,
            @Size(max = 150, message = "Bio can be at most 150 characters") String bio,
            @Size(max = 500) @Pattern(regexp = "|https://res\\.cloudinary\\.com/\\S+", message = "Invalid photo URL") String avatarUrl) {}

    public record AddressRequest(@NotBlank @Size(max = 80) String name,
            @NotNull @Pattern(regexp = "[6-9]\\d{9}", message = "Enter a valid 10 digit mobile number") String phone,
            @NotBlank @Size(max = 150) String line, @NotBlank @Size(max = 60) String city,
            @NotBlank @Size(max = 60) String state,
            @NotNull @Pattern(regexp = "[1-9]\\d{5}", message = "Enter a valid 6 digit PIN code") String pincode,
            @Pattern(regexp = "|Home|Work|Other", message = "Invalid address type") String label) {}

    public record DeleteAccount(@NotBlank String password) {}

    private static final Map<String, Boolean> DEFAULT_PREFS = Map.of(
            "emailOrders", true, "emailOffers", false, "whatsappOrders", true,
            "showReviewName", true, "personalizedRecs", true);

    private final AddressRepository addresses;
    private final CartItemRepository cart;
    private final PasswordEncoder encoder;
    private final ObjectMapper mapper;
    private final EntityManager em;

    public ProfileController(AddressRepository addresses, CartItemRepository cart, PasswordEncoder encoder,
                             ObjectMapper mapper, EntityManager em) {
        this.addresses = addresses;
        this.cart = cart;
        this.encoder = encoder;
        this.mapper = mapper;
        this.em = em;
    }

    private static String nz(String s) { return s == null ? "" : s; }

    @GetMapping("/profile")
    public Profile profile(@AuthenticationPrincipal AuthUser user) {
        User u = em.find(User.class, user.id());
        return new Profile(u.getName(), u.getEmail(), nz(u.getPhone()), nz(u.getGender()),
                u.getDob() == null ? "" : u.getDob(), nz(u.getBio()), nz(u.getAvatarUrl()));
    }

    @PatchMapping("/profile")
    @Transactional
    public Profile update(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody ProfileUpdate req) {
        User u = em.find(User.class, user.id());
        u.setName(req.name().trim()); // email yahan se nahi badalta
        u.setPhone(nz(req.phone()));
        u.setGender(nz(req.gender()));
        u.setDob(nz(req.dob()));
        u.setBio(nz(req.bio()).trim());
        u.setAvatarUrl(nz(req.avatarUrl()));
        return profile(user);
    }

    /* ---------- Preferences (notification + privacy) ---------- */
    @GetMapping("/preferences")
    public Map<String, Boolean> prefs(@AuthenticationPrincipal AuthUser user) {
        Map<String, Boolean> out = new LinkedHashMap<>(DEFAULT_PREFS);
        String raw = em.find(User.class, user.id()).getPrefs();
        if (raw != null && !raw.isBlank()) {
            try {
                Map<String, Boolean> saved = mapper.readValue(raw, new TypeReference<Map<String, Boolean>>() {});
                saved.forEach((k, v) -> { if (DEFAULT_PREFS.containsKey(k) && v != null) out.put(k, v); });
            } catch (Exception ignored) { /* kharab data ho to defaults */ }
        }
        return out;
    }

    @PutMapping("/preferences")
    @Transactional
    public Map<String, Boolean> savePrefs(@AuthenticationPrincipal AuthUser user, @RequestBody Map<String, Boolean> body) {
        Map<String, Boolean> clean = new LinkedHashMap<>(DEFAULT_PREFS);
        body.forEach((k, v) -> { if (DEFAULT_PREFS.containsKey(k) && v != null) clean.put(k, v); });
        try {
            em.find(User.class, user.id()).setPrefs(mapper.writeValueAsString(clean));
        } catch (Exception e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Could not save preferences");
        }
        return clean;
    }

    /* ---------- Addresses ---------- */
    @GetMapping("/addresses")
    public List<Address> list(@AuthenticationPrincipal AuthUser user) {
        return addresses.findByUserIdOrderByIdDesc(user.id()).stream()
                .sorted((a, b) -> Boolean.compare(Boolean.TRUE.equals(b.getIsDefault()), Boolean.TRUE.equals(a.getIsDefault())))
                .toList();
    }

    @PostMapping("/addresses")
    @Transactional
    public Address add(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody AddressRequest req) {
        List<Address> mine = addresses.findByUserIdOrderByIdDesc(user.id());
        if (mine.size() >= 10) {
            throw new ApiException(HttpStatus.CONFLICT, "You can save up to 10 addresses");
        }
        Address a = new Address();
        a.setUserId(user.id());
        a.setName(req.name().trim());
        a.setPhone(req.phone());
        a.setLine(req.line().trim());
        a.setCity(req.city().trim());
        a.setState(req.state().trim());
        a.setPincode(req.pincode());
        a.setLabel(req.label() == null || req.label().isBlank() ? "Home" : req.label());
        a.setIsDefault(mine.isEmpty()); // pehla address apne aap default
        return addresses.save(a);
    }

    @PostMapping("/addresses/{id}/default")
    @Transactional
    public void makeDefault(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        List<Address> mine = addresses.findByUserIdOrderByIdDesc(user.id());
        if (mine.stream().noneMatch(a -> a.getId().equals(id))) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Address not found");
        }
        mine.forEach(a -> a.setIsDefault(a.getId().equals(id)));
    }

    @DeleteMapping("/addresses/{id}")
    @Transactional
    public void delete(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        addresses.findById(id).filter(a -> a.getUserId().equals(user.id())).ifPresent(a -> {
            boolean wasDefault = Boolean.TRUE.equals(a.getIsDefault());
            addresses.delete(a);
            if (wasDefault) { // default hata to sabse naya address default
                addresses.findByUserIdOrderByIdDesc(user.id()).stream()
                        .filter(x -> !x.getId().equals(id)).findFirst().ifPresent(x -> x.setIsDefault(true));
            }
        });
    }

    /* ---------- Delete account ---------- */
    @DeleteMapping
    @Transactional
    public Map<String, Object> deleteAccount(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody DeleteAccount req) {
        User u = em.find(User.class, user.id());
        if (u.getRole() != Role.CUSTOMER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only customer accounts can be deleted here");
        }
        if (!encoder.matches(req.password(), u.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password is incorrect");
        }
        try {
            cart.deleteByUserId(u.getId());
            addresses.deleteAll(addresses.findByUserIdOrderByIdDesc(u.getId()));
            em.createQuery("delete from WishlistItem w where w.userId = :id").setParameter("id", u.getId()).executeUpdate();
            em.remove(u);
            em.flush();
        } catch (DataIntegrityViolationException e) {
            throw new ApiException(HttpStatus.CONFLICT, "This account has existing orders, so it cannot be deleted. Please contact support.");
        }
        return Map.of("ok", true);
    }
}