package com.example.shop.service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.example.shop.exception.ApiException;
import com.example.shop.repository.DeliveryZoneRepository;

/** Admin ne koi area set nahi kiya to delivery par koi rok nahi lagti. */
@Service
public class DeliveryService {
    public record Result(boolean configured, boolean available, int days) {}

    private static final Pattern PIN = Pattern.compile("(?<!\\d)[1-9]\\d{5}(?!\\d)");

    private final DeliveryZoneRepository zones;

    public DeliveryService(DeliveryZoneRepository zones) {
        this.zones = zones;
    }

    public Result check(String pincode) {
        if (!PIN.matcher(pincode).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Enter a valid 6 digit PIN code");
        }
        if (zones.count() == 0) return new Result(false, true, 0);
        return zones.findByPrefix(pincode.substring(0, 3))
                .map(z -> new Result(true, true, z.getDays()))
                .orElseGet(() -> new Result(true, false, 0));
    }

    /** Checkout: address mein likha aakhri PIN code jaancho. */
    public void requireDeliverable(String address) {
        if (zones.count() == 0) return;
        Matcher m = PIN.matcher(address);
        String pin = null;
        while (m.find()) pin = m.group();
        if (pin == null) throw new ApiException(HttpStatus.BAD_REQUEST, "Add your 6 digit PIN code to the address");
        if (!check(pin).available()) {
            throw new ApiException(HttpStatus.CONFLICT, "Sorry, we do not deliver to PIN code " + pin + " yet");
        }
    }
}
