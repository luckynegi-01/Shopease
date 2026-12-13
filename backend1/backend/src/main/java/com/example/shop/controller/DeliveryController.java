package com.example.shop.controller;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.entity.DeliveryZone;
import com.example.shop.repository.DeliveryZoneRepository;
import com.example.shop.service.DeliveryService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

@RestController
@RequestMapping("/api")
public class DeliveryController {
    public record ZoneRequest(@NotNull @Pattern(regexp = "[1-9]\\d{2}", message = "Enter the first 3 digits of the PIN code") String prefix,
            @Min(1) @Max(30) int days) {}

    private final DeliveryZoneRepository zones;
    private final DeliveryService delivery;

    public DeliveryController(DeliveryZoneRepository zones, DeliveryService delivery) {
        this.zones = zones;
        this.delivery = delivery;
    }

    @GetMapping("/delivery/{pincode}")
    public DeliveryService.Result check(@PathVariable String pincode) {
        return delivery.check(pincode);
    }

    @GetMapping("/delivery-zones")
    @PreAuthorize("hasRole('ADMIN')")
    public List<DeliveryZone> list() {
        return zones.findAll();
    }

    /** Area pehle se ho to sirf din badal jate hain. */
    @PostMapping("/delivery-zones")
    @PreAuthorize("hasRole('ADMIN')")
    public DeliveryZone save(@Valid @RequestBody ZoneRequest req) {
        DeliveryZone z = zones.findByPrefix(req.prefix()).orElseGet(DeliveryZone::new);
        z.setPrefix(req.prefix());
        z.setDays(req.days());
        return zones.save(z);
    }

    @DeleteMapping("/delivery-zones/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public void delete(@PathVariable Long id) {
        zones.deleteById(id);
    }
}
