package com.example.shop.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.entity.Address;
import com.example.shop.entity.User;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.AddressRepository;
import com.example.shop.security.AuthUser;

import jakarta.persistence.EntityManager;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Profile aur saved addresses. Har user sirf apna data dekh aur badal sakta hai. */
@RestController
@RequestMapping("/api/account")
public class ProfileController {
    public record Profile(@NotBlank @Size(max = 80) String name, String email) {}
    public record AddressRequest(@NotBlank @Size(max = 80) String name,
            @NotNull @Pattern(regexp = "[6-9]\\d{9}", message = "Enter a valid 10 digit mobile number") String phone,
            @NotBlank @Size(max = 150) String line, @NotBlank @Size(max = 60) String city,
            @NotBlank @Size(max = 60) String state,
            @NotNull @Pattern(regexp = "[1-9]\\d{5}", message = "Enter a valid 6 digit PIN code") String pincode) {}

    private final AddressRepository addresses;
    private final EntityManager em;

    public ProfileController(AddressRepository addresses, EntityManager em) {
        this.addresses = addresses;
        this.em = em;
    }

    @GetMapping("/profile")
    public Profile profile(@AuthenticationPrincipal AuthUser user) {
        User u = em.find(User.class, user.id());
        return new Profile(u.getName(), u.getEmail());
    }

    @PatchMapping("/profile")
    @Transactional
    public void rename(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody Profile req) {
        em.find(User.class, user.id()).setName(req.name().trim()); // email yahan se nahi badalta
    }

    @GetMapping("/addresses")
    public List<Address> list(@AuthenticationPrincipal AuthUser user) {
        return addresses.findByUserIdOrderByIdDesc(user.id());
    }

    @PostMapping("/addresses")
    public Address add(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody AddressRequest req) {
        if (addresses.findByUserIdOrderByIdDesc(user.id()).size() >= 10) {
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
        return addresses.save(a);
    }

    @DeleteMapping("/addresses/{id}")
    public void delete(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        addresses.findById(id).filter(a -> a.getUserId().equals(user.id())).ifPresent(addresses::delete);
    }
}
